package dev.rewindamp;

import java.awt.Component;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.*;
import org.json.JSONObject;

/** Runs in its own graphical process with injected, synthetic sessions and private temporary storage. */
public final class DesktopStartupTest {
    public static void main(String[] args) throws Exception {
        Path temp = Files.createTempDirectory("mixarr-startup-test");
        int result = 1;
        try {
            AtomicReference<DesktopApp> app = new AtomicReference<>();
            SwingUtilities.invokeAndWait(() -> {
                try { DesktopTheme.apply(); app.set(new DesktopApp(temp, JSONObject::new, () -> true)); }
                catch (Exception e) { throw new RuntimeException(e); }
            });
            waitFor(() -> !get(app.get(), "restoring", Boolean.class));
            check(app.get(), false);
            SwingUtilities.invokeAndWait(() -> {
                try {
                    var restore = DesktopApp.class.getDeclaredMethod("restore", Callable.class);
                    restore.setAccessible(true);
                    restore.invoke(app.get(), (Callable<JSONObject>) () -> new JSONObject().put("mixarr", true));
                } catch (Exception e) { throw new RuntimeException(e); }
            });
            // Flush the worker callback before continuing with the malformed saved session.
            waitFor(() -> get(app.get(), "status", JLabel.class).getText().contains("Please sign in again"));
            check(app.get(), false);
            DesktopSignIn form = get(app.get(), "signIn", DesktopSignIn.class);
            SwingUtilities.invokeAndWait(() -> {
                form.server.setText("http://127.0.0.1:1");
                form.user.setText("synthetic-user");
                form.password.setText("synthetic-password");
                form.submit.doClick();
            });
            waitFor(() -> !get(app.get(), "connectingMusic", Boolean.class));
            check(app.get(), false);
            SwingUtilities.invokeAndWait(() -> {
                assert form.submit.isEnabled() : "A failed login must allow retry";
                assert form.password.getPassword().length == 0;
                if (args.length > 0) {
                    try {
                        JFrame frame = get(app.get(), "frame", JFrame.class);
                        var image = new java.awt.image.BufferedImage(frame.getWidth(), frame.getHeight(), java.awt.image.BufferedImage.TYPE_INT_RGB);
                        var graphics = image.createGraphics();
                        frame.paint(graphics);
                        graphics.dispose();
                        javax.imageio.ImageIO.write(image, "png", Path.of(args[0]).toFile());
                    } catch (Exception e) { throw new RuntimeException(e); }
                }
                form.demo.doClick();
            });
            waitFor(() -> get(app.get(), "musicDeck", DesktopPlayer.Deck.class) != null);
            check(app.get(), true);
            SwingUtilities.invokeAndWait(() -> {
                Timer confirm = new Timer(100, event -> {
                    for (java.awt.Window window : java.awt.Window.getWindows()) {
                        if (window instanceof JDialog dialog && dialog.isShowing()) {
                            JOptionPane pane = findOption(dialog);
                            if (pane != null) pane.setValue(JOptionPane.OK_OPTION);
                        }
                    }
                });
                confirm.start();
                try { get(app.get(), "musicConnection", JButton.class).doClick(); }
                finally { confirm.stop(); }
            });
            check(app.get(), false);
            testProgressiveLibrary(app.get());
            System.out.println("Linux startup checks passed: signed out, failed sign-in, malformed saved session, Demo, sign-out, saved session, progressive library");
            result = 0;
        } catch (Throwable error) {
            error.printStackTrace();
        } finally {
            try (var files = Files.walk(temp)) {
                for (Path file : files.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(file);
            }
            System.exit(result);
        }
    }

    private static void testProgressiveLibrary(DesktopApp app) throws Exception {
        var allowRemaining = new java.util.concurrent.CountDownLatch(1);
        var waiting = new java.util.concurrent.CountDownLatch(1);
        var server = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());
        server.createContext("/", exchange -> {
            if (exchange.getRequestURI().getPath().equals("/expired")) {
                exchange.sendResponseHeaders(401, -1);
                exchange.close();
                return;
            }
            org.json.JSONArray items = new org.json.JSONArray();
            if (exchange.getRequestURI().getPath().equals("/api/v1/music/tracks")) {
                int offset = Integer.parseInt(exchange.getRequestURI().getQuery().split("offset=")[1].split("&")[0]);
                if (offset == 100) {
                    waiting.countDown();
                    try { if (!allowRemaining.await(20, java.util.concurrent.TimeUnit.SECONDS)) throw new java.io.IOException("Test timed out"); }
                    catch (InterruptedException error) { Thread.currentThread().interrupt(); throw new java.io.IOException(error); }
                }
                for (int i = offset; i < Math.min(offset + 100, 225); i++)
                    items.put(new JSONObject().put("id", i + 1).put("title", "Fixture " + i).put("artist", "Synthetic Artist"));
            }
            byte[] body = new JSONObject().put("items", items).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (var stream = exchange.getResponseBody()) { stream.write(body); }
        });
        server.start();
        try {
            SwingUtilities.invokeAndWait(() -> {
                try {
                    var restore = DesktopApp.class.getDeclaredMethod("restore", Callable.class);
                    restore.setAccessible(true);
                    restore.invoke(app, (Callable<JSONObject>) () -> new JSONObject().put("mixarr", true)
                        .put("server", "http://127.0.0.1:" + server.getAddress().getPort()).put("token", "synthetic-token").put("user", "1"));
                } catch (Exception e) { throw new RuntimeException(e); }
            });
            if (!waiting.await(10, java.util.concurrent.TimeUnit.SECONDS)) throw new AssertionError("Second page was not requested");
            waitFor(() -> rowCount(app) == 100);
            check(app, true);
            SwingUtilities.invokeAndWait(() -> {
                assert get(app, "libraryIncomplete", Boolean.class);
                assert get(app, "libraryProgressPanel", JPanel.class).isShowing();
                assert get(app, "libraryDownload", JLabel.class).getText().contains("Downloading remaining library");
                assert get(app, "musicDeck", DesktopPlayer.Deck.class).store.cachedTracks("catalog:Tracks::") == null
                    : "Partial results must never replace the complete cache";
            });
            allowRemaining.countDown();
            waitFor(() -> rowCount(app) == 225 && !get(app, "libraryIncomplete", Boolean.class));
            SwingUtilities.invokeAndWait(() -> {
                assert get(app, "musicDeck", DesktopPlayer.Deck.class).store.cachedTracks("catalog:Tracks::").size() == 225;
                assert !get(app, "libraryProgressPanel", JPanel.class).isShowing();
            });
            JellyfinApi api = get(app, "jellyfin", JellyfinApi.class);
            SwingUtilities.invokeAndWait(() -> get(app, "frame", JFrame.class).setVisible(false));
            try { api.request("GET", "/expired", null); throw new AssertionError(); }
            catch (java.io.IOException expected) {}
            waitFor(() -> get(app, "musicDeck", DesktopPlayer.Deck.class) == null
                && !get(app, "connectingMusic", Boolean.class));
            check(app, false);
            SwingUtilities.invokeAndWait(() -> {
                assert get(app, "signIn", DesktopSignIn.class).submit.isEnabled();
                assert get(app, "status", JLabel.class).getText().contains("Please sign in again");
                assert get(app, "podcastDeck", DesktopPlayer.Deck.class) == null;
            });
        } finally { allowRemaining.countDown(); server.stop(0); }
    }

    private static int rowCount(DesktopApp app) {
        try {
            Object rows = get(app, "music", Object.class);
            var field = rows.getClass().getDeclaredField("model");
            field.setAccessible(true);
            return ((DefaultListModel<?>) field.get(rows)).size();
        } catch (Exception e) { throw new RuntimeException(e); }
    }

    private static JOptionPane findOption(java.awt.Container parent) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JOptionPane pane) return pane;
            if (child instanceof java.awt.Container nested) {
                JOptionPane pane = findOption(nested);
                if (pane != null) return pane;
            }
        }
        return null;
    }

    private static void check(DesktopApp app, boolean connected) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            assert get(app, "signIn", DesktopSignIn.class).isShowing() != connected;
            assert get(app, "tabs", JTabbedPane.class).isShowing() == connected;
            assert get(app, "transport", JPanel.class).isShowing() == connected;
        });
    }

    private static <T> T get(DesktopApp app, String name, Class<T> type) {
        try {
            var field = DesktopApp.class.getDeclaredField(name);
            field.setAccessible(true);
            return type.cast(field.get(app));
        } catch (Exception e) { throw new RuntimeException(e); }
    }

    private static void waitFor(Callable<Boolean> condition) throws Exception {
        for (int i = 0; i < 300; i++) {
            AtomicReference<Boolean> ready = new AtomicReference<>();
            SwingUtilities.invokeAndWait(() -> {
                try { ready.set(condition.call()); }
                catch (Exception e) { throw new RuntimeException(e); }
            });
            if (ready.get()) return;
            Thread.sleep(100);
        }
        throw new AssertionError("Timed out waiting for startup state");
    }
}
