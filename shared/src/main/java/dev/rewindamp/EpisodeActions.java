package dev.rewindamp;

import org.json.JSONObject;

/** Snapshot of the selected episode, independent of the currently playing item. */
final class EpisodeActions {
    final String show, title, status, playLabel;

    EpisodeActions(JSONObject episode) {
        show = episode.optString("show_title", "");
        title = episode.optString("title", "");
        long position = (long)(episode.optDouble("position", 0) * 1000);
        long duration = (long)(episode.optDouble("duration", 0) * 1000);
        playLabel = position > 0 ? "Resume" : "Play";
        String state = switch (episode.optString("state")) {
            case "played" -> "Played";
            case "dismissed" -> "Dismissed";
            default -> position > 0 ? "In progress" : "Unplayed";
        };
        String time = position > 0 ? Track.time(position) : "";
        if (duration > 0) time += (position > 0 ? " / " : "") + Track.time(duration);
        status = time.isEmpty() ? state : state + "  ·  " + time;
    }
}
