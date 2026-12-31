package dev.rewindamp;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/** Native music API used by both player clients. The base class also reads legacy fixtures. */
final class MixarrMusicApi extends JellyfinApi {
    private static final String MUSIC = "/api/v1/music";
    private final JSONObject migration;
    private final java.util.Map<String,String> aliases = new java.util.concurrent.ConcurrentHashMap<>();

    private MixarrMusicApi(String server, String token, String account, JSONObject migration) {
        super(server, token, account, "mixarr");
        this.migration = migration;
    }

    static MixarrMusicApi signIn(String server, String username, String password) throws Exception {
        String address = normalizeServer(server);
        String host = URI.create(address).getHost();
        if (!address.startsWith("https://") && !List.of("127.0.0.1","localhost","10.0.2.2","[::1]").contains(host))
            throw new IllegalArgumentException("Use HTTPS for your Mixarr server.");
        MixarrMusicApi client = new MixarrMusicApi(address, "", "", new JSONObject());
        JSONObject result = client.request("POST", "/api/v1/device/login", new JSONObject().put("username",username).put("password",password));
        return new MixarrMusicApi(address, result.getString("access_token"), Long.toString(result.getJSONObject("user").getLong("id")),
            result.optJSONObject("storage") == null ? new JSONObject() : result.getJSONObject("storage"));
    }

    static JellyfinApi restore(JSONObject state, String platform) throws Exception {
        String address = normalizeServer(state.getString("server"));
        String token = state.getString("token"), user = state.getString("user");
        if (state.optBoolean("mixarr")) return new MixarrMusicApi(address,token,user,
            state.optJSONObject("migration") == null ? new JSONObject() : state.getJSONObject("migration"));
        return new JellyfinApi(address,token,user,state.getString("device"),platform);
    }

    JSONObject state() throws Exception {
        return new JSONObject().put("mixarr",true).put("server",server).put("token",token)
            .put("user",userId).put("device",deviceId).put("migration",migration);
    }

    String storageServer() { return migrationValue("jellyfin","server",server); }
    String storageUser() { return migrationValue("jellyfin","account",userId); }

    private String migrationValue(String kind,String key,String fallback) {
        JSONObject value=migration.optJSONObject(kind);
        if(value==null || value.isNull("server") || value.optString("server").isBlank())return fallback;
        String result=value.optString(key,fallback);
        return key.equals("server") ? normalizeServer(result) : result;
    }

    PodcastApi podcast() {
        PodcastApi client = new PodcastApi(server,token,userId,true,migrationValue("podcast","server",server),
            migrationValue("podcast","account",userId));
        client.session = session;
        return client;
    }

    MixarrApi acquisition() { return MixarrApi.forDevice(this); }
    @Override String authorization() { return "Bearer " + token; }

    @Override JSONObject request(String method, String path, JSONObject body) throws Exception {
        if (path.equals("/Sessions/Logout")) return super.request("POST","/api/v1/logout",new JSONObject());
        if (path.startsWith("/Sessions/Playing")) {
            String track = nativeId(body.getString("ItemId"));
            return super.request("POST", MUSIC+"/history",new JSONObject().put("track_id",Long.parseLong(track))
                .put("session_id",body.getString("PlaySessionId")).put("position_ms",body.optLong("PositionTicks")/10000));
        }
        return super.request(method,path,body);
    }

    private String nativeId(String id) throws Exception {
        if (id.matches("[1-9][0-9]*")) return id;
        String cached=aliases.get(id);
        if(cached!=null)return cached;
        String resolved=Long.toString(request("GET",MUSIC+"/legacy-track/"+UrlEncoding.encode(id),null).getLong("id"));
        aliases.put(id,resolved);
        return resolved;
    }

    private Track row(JSONObject data) {
        String id=data.optString("id");
        if(!storageUser().equals(userId) && !data.isNull("legacy_id") && !data.optString("legacy_id").isBlank()) {
            String legacy=data.optString("legacy_id");
            aliases.put(legacy,id);
            id=legacy;
        }
        return new Track(id,data.optString("title"),data.optString("artist"),data.optString("album"),"Audio",
            data.optString("entry_id",""),data.optLong("duration_ms"),data.optBoolean("has_artwork")?id:"",data.optBoolean("has_artwork")?"cover":"",data.optBoolean("favourite"));
    }

    private List<Track> list(String path, String type) throws Exception {
        return parseList(request("GET",MUSIC+path,null).getJSONArray("items"),type);
    }

    private List<Track> parseList(JSONArray entries,String type) throws org.json.JSONException {
        List<Track> result=new ArrayList<>();
        for(int i=0;i<entries.length();i++){
            JSONObject item=entries.getJSONObject(i);
            switch(type){
                case "Playlist" -> result.add(new Track(item.getString("id"),item.getString("name"),"","","Playlist","",0));
                case "MusicAlbum" -> result.add(new Track(item.getString("id"),item.getString("album"),item.optString("artist"),"","MusicAlbum","",0));
                default -> { if(item.optBoolean("audio",true))result.add(row(item)); }
            }
        }
        return result;
    }

    @Override List<Track> items(String type,String search,String parent,int start) throws Exception {
        return browse(type.equals("MusicAlbum")?"Albums":type.equals("Playlist")?"Playlists":"Tracks",search,parent,parent==null?"":"MusicAlbum",start);
    }

    @Override List<Track> browse(String section,String search,String parent,String parentType,int start) throws Exception {
        if(parent!=null&&parentType.equals("Playlist"))return start==0?playlistItems(parent):List.of();
        if(parent==null&&section.equals("Albums"))return start==0?list("/albums","MusicAlbum"):List.of();
        if(parent==null&&section.equals("Playlists"))return start==0?list("/playlists","Playlist"):List.of();
        String view=List.of("Artists","Favourites","History").contains(section)?section.toLowerCase(Locale.ROOT):"tracks";
        return list("/tracks?offset="+start+"&limit=100&view="+view+"&q="+UrlEncoding.encode(search)+
            (parent==null?"":"&album="+UrlEncoding.encode(parent)),"Audio");
    }

    private record Page(List<Track> rows,int consumed,boolean complete) {}

    private Page page(String section,String search,String parent,String parentType,int offset,int limit) throws Exception {
        if(parent!=null&&parentType.equals("Playlist")||parent==null&&List.of("Albums","Playlists").contains(section))
            return new Page(browse(section,search,parent,parentType,offset),0,true);
        String view=List.of("Artists","Favourites","History").contains(section)?section.toLowerCase(Locale.ROOT):"tracks";
        JSONObject response=request("GET",MUSIC+"/tracks?offset="+offset+"&limit="+limit+"&view="+view+"&q="+UrlEncoding.encode(search)
            +(parent==null?"":"&album="+UrlEncoding.encode(parent)),null);
        JSONArray entries=response.getJSONArray("items");
        int total=response.optInt("total",-1);
        // Advance by the server's raw rows so server-side caps and filtered non-audio rows cannot truncate the library.
        return new Page(parseList(entries,"Audio"),entries.length(),entries.length()==0||total>=0&&offset+entries.length()>=total);
    }

    @Override List<Track> browseAll(String section,String search,String parent,String parentType) throws Exception {
        return fetchAll(section,search,parent,parentType,10_000,null);
    }

    @Override List<Track> browseAll(String section,String search,String parent,String parentType,
            java.util.function.Consumer<List<Track>> progress) throws Exception {
        return fetchAll(section,search,parent,parentType,10_000,progress);
    }

    @Override List<Track> browseAll(String section,String search,String parent,String parentType,int pageSize,
            java.util.function.Consumer<List<Track>> progress,
            java.util.function.Consumer<LibraryTransfer> transfer) throws Exception {
        if(pageSize<1||pageSize>10_000)throw new IllegalArgumentException("Invalid library page size");
        return observeTransfer(() -> fetchAll(section,search,parent,parentType,pageSize,progress),transfer);
    }

    private List<Track> fetchAll(String section,String search,String parent,String parentType,int pageSize,
            java.util.function.Consumer<List<Track>> progress) throws Exception {
        List<Track> result=new ArrayList<>();
        long publishedAt=0;
        int publishedSize=0;
        for(int offset=0;;){
            if(Thread.currentThread().isInterrupted())throw new java.io.InterruptedIOException("Search superseded");
            Page page=page(section,search,parent,parentType,offset,pageSize);
            if(Thread.currentThread().isInterrupted())throw new java.io.InterruptedIOException("Search superseded");
            result.addAll(page.rows);
            long now=System.nanoTime();
            if(progress!=null&&!page.rows.isEmpty()&&(offset==0||page.complete||now-publishedAt>=250_000_000L)){
                progress.accept(List.copyOf(result));
                publishedAt=now;
                publishedSize=result.size();
            }
            if(page.complete){
                if(progress!=null&&publishedSize!=result.size())progress.accept(List.copyOf(result));
                return result;
            }
            offset+=page.consumed;
        }
    }

    @Override List<Track> allTracks(String id,String type) throws Exception { return browseAll("Tracks","",id,type); }
    @Override List<Track> playlistItems(String id) throws Exception { return list("/playlists/"+UrlEncoding.encode(id),"Audio"); }
    @Override Track item(String id) throws Exception { return row(request("GET",MUSIC+"/tracks/"+nativeId(id),null)); }

    private JSONArray ids(List<Track> tracks) throws Exception {
        JSONArray ids=new JSONArray();
        for(Track track:tracks)ids.put(Long.parseLong(nativeId(track.id)));
        return ids;
    }

    private JSONArray entries(List<Track> tracks) throws IOException {
        JSONArray ids=new JSONArray();
        for(Track track:tracks){
            if(!track.entryId.matches("[1-9][0-9]*"))throw new IOException("Refresh the playlist and retry.");
            ids.put(Long.parseLong(track.entryId));
        }
        return ids;
    }

    @Override void create(String name,List<Track> tracks) throws Exception {
        request("POST",MUSIC+"/playlists",new JSONObject().put("name",name).put("track_ids",ids(tracks)));
    }
    private void change(String id,JSONObject body) throws Exception {
        request("PUT",MUSIC+"/playlists/"+UrlEncoding.encode(id),body);
    }
    @Override void rename(String id,String name) throws Exception { change(id,new JSONObject().put("name",name)); }
    @Override void add(String id,Track track) throws Exception { addMany(id,List.of(track)); }
    @Override void addMany(String id,List<Track> tracks) throws Exception { change(id,new JSONObject().put("track_ids",ids(tracks))); }
    @Override void remove(String id,Track track) throws Exception { removeMany(id,List.of(track)); }
    @Override void removeMany(String id,List<Track> tracks) throws Exception { change(id,new JSONObject().put("entry_ids",entries(tracks))); }
    @Override void move(String id,Track track,int index) throws Exception {
        change(id,new JSONObject().put("entry_ids",entries(List.of(track))).put("index",index));
    }
    @Override void favorite(Track track,boolean value) throws Exception {
        request("PUT",MUSIC+"/tracks/"+nativeId(track.id)+"/favourite",new JSONObject().put("value",value));
    }

    @Override String stream(Track track) { return server+MUSIC+"/tracks/"+UrlEncoding.encode(track.id)+"/audio"; }
    @Override String downloadUrl(Track track) { return stream(track); }
    @Override String imageUrl(Track track) { return track.imageId.isBlank()?"":server+MUSIC+"/tracks/"+UrlEncoding.encode(track.id)+"/artwork"; }
}
