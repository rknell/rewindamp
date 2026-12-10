package dev.rewindamp;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.JSONObject;
import org.junit.Test;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;

@androidx.annotation.OptIn(markerClass=androidx.media3.common.util.UnstableApi.class)
public class UnifiedMixarrIntegrationTest {
    @Test public void oneSignInSupportsBothDecksAndSeeking() throws Exception {
        org.junit.Assume.assumeTrue("Run with the isolated Mixarr backend fixture",
            "true".equals(InstrumentationRegistry.getArguments().getString("mixarrFixture")));
        var instrumentation=InstrumentationRegistry.getInstrumentation();
        Context context=instrumentation.getTargetContext();
        SessionStore.clear(context);
        PodcastSession.clear(context);
        MainActivity activity=(MainActivity)instrumentation.startActivitySync(new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        try {
            instrumentation.runOnMainSync(()->{
                View root=activity.getWindow().getDecorView();
                ((EditText)find(root,"https://mixarr.example.com",true)).setText("http://10.0.2.2:18101");
                ((EditText)find(root,"Username",true)).setText("fixture-admin");
                ((EditText)find(root,"Password",true)).setText("fixture-mixarr-password");
                find(root,"SIGN IN TO MIXARR",false).performClick();
            });
            waitFor(()->SessionStore.load(context) instanceof MixarrMusicApi);
            var music=(MixarrMusicApi)SessionStore.load(context);
            PodcastApi podcasts=PodcastSession.load(context);
            assertNotNull(podcasts);
            assertEquals(music.token,podcasts.token);
            assertEquals(music.server,podcasts.server);
            Track song=music.browseAll("Tracks","Fixture Track",null,"").get(0);
            assertEquals("Fixture Artist",song.artist);
            music.create("Android unified fixture",java.util.List.of(song,song));
            String playlist=music.browseAll("Playlists","",null,"").stream().filter(x->x.name.equals("Android unified fixture")).findFirst().orElseThrow().id;
            assertNotEquals(music.playlistItems(playlist).get(0).entryId,music.playlistItems(playlist).get(1).entryId);
            var musicFuture=new MediaController.Builder(context,new SessionToken(context,new ComponentName(context,PlaybackService.class))).buildAsync();
            var musicController=musicFuture.get(15,TimeUnit.SECONDS);
            try {
                instrumentation.runOnMainSync(()->{
                    musicController.setMediaItem(OfflineLibrary.get(context,music).media(song),10000);
                    musicController.prepare();
                    musicController.play();
                });
                waitFor(()->isPlaying(musicController));
            } finally {
                instrumentation.runOnMainSync(musicController::pause);
                instrumentation.runOnMainSync(()->MediaController.releaseFuture(musicFuture));
            }
            PodcastLibrary[] podcastLibrary={null};
            instrumentation.runOnMainSync(()->podcastLibrary[0]=PodcastLibrary.get(context,podcasts));
            JSONObject episode=podcastLibrary[0].episodes(null,false,0).get(0);
            var podcastFuture=new MediaController.Builder(context,new SessionToken(context,new ComponentName(context,PodcastPlaybackService.class))).buildAsync();
            var podcastController=podcastFuture.get(15,TimeUnit.SECONDS);
            try {
                instrumentation.runOnMainSync(()->{
                    podcastController.setMediaItem(podcastLibrary[0].media(episode),18000);
                    podcastController.prepare();
                    podcastController.play();
                });
                waitFor(()->isPlaying(podcastController));
                instrumentation.runOnMainSync(()->{podcastController.pause();podcastController.seekTo(22000);});
                waitFor(()->{
                    long[] position={0};
                    instrumentation.runOnMainSync(()->position[0]=podcastController.getCurrentPosition());
                    return Math.abs(position[0]-22000)<1500;
                });
            } finally {
                instrumentation.runOnMainSync(()->MediaController.releaseFuture(podcastFuture));
            }
        } finally {
            instrumentation.runOnMainSync(activity::finish);
            context.stopService(new Intent(context,PlaybackService.class));
            context.stopService(new Intent(context,PodcastPlaybackService.class));
            SessionStore.clear(context);
        }
    }

    private static boolean isPlaying(MediaController controller) {
        boolean[] playing={false};
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->playing[0]=controller.isPlaying());
        return playing[0];
    }

    private static View find(View root,String text,boolean hint) {
        if(root instanceof TextView field && text.contentEquals(hint && field.getHint()!=null ? field.getHint() : field.getText()))return root;
        if(root instanceof ViewGroup group)for(int i=0;i<group.getChildCount();i++){
            View match=find(group.getChildAt(i),text,hint);
            if(match!=null)return match;
        }
        return null;
    }

    private static void waitFor(java.util.function.BooleanSupplier ready) throws InterruptedException {
        long timeout=System.nanoTime()+TimeUnit.SECONDS.toNanos(20);
        while(!ready.getAsBoolean()){
            if(System.nanoTime()>timeout)fail("Timed out waiting for player");
            Thread.sleep(100);
        }
    }
}
