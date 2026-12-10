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
                try { DesktopTheme.apply(); app.set(new DesktopApp(temp, JSONObject::new)); }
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
            // Existing saved sessions skip the form without signing in or touching a real keyring.
            SwingUtilities.invokeAndWait(() -> {
                try {
                    var restore = DesktopApp.class.getDeclaredMethod("restore", Callable.class);
                    restore.setAccessible(true);
                    restore.invoke(app.get(), (Callable<JSONObject>) () -> new JSONObject().put("mixarr", true)
                        .put("server", "http://127.0.0.1:1").put("token", "synthetic-token").put("user", "1"));
                } catch (Exception e) { throw new RuntimeException(e); }
            });
            waitFor(() -> get(app.get(), "musicDeck", DesktopPlayer.Deck.class) != null);
            check(app.get(), true);
            System.out.println("Linux startup checks passed: signed out, failed sign-in, malformed saved session, Demo, sign-out, saved session");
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
