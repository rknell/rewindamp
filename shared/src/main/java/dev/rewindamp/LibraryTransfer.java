package dev.rewindamp;

import java.util.Locale;

/** Bytes read from the current library response; unknown lengths never become guessed percentages. */
record LibraryTransfer(int batch, long receivedBytes, long totalBytes) {
    int percent() {
        if (totalBytes < 0) return -1;
        if (totalBytes == 0) return 100;
        return (int)Math.min(100, receivedBytes * 100.0 / totalBytes);
    }

    String caption(boolean initial) {
        String title = batch > 1 ? "Downloading remaining library…" : initial
            ? "Initial download… please wait" : "Refreshing library…";
        return title + " · " + size(receivedBytes) + (totalBytes >= 0 ? " / " + size(totalBytes) : " received");
    }

    private static String size(long bytes) {
        if (bytes < 1000) return bytes + " B";
        return String.format(Locale.ROOT, "%.1f %s", bytes / (bytes < 1_000_000 ? 1000.0 : 1_000_000.0),
            bytes < 1_000_000 ? "KB" : "MB");
    }
}
