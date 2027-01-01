package dev.rewindamp;

import java.awt.*;
import java.awt.event.*;
import java.nio.file.Path;
import javax.swing.*;

/** Isolated window chrome checks; no sessions, keyring or network access. */
public final class DesktopWindowTest {
    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            DesktopTheme.apply();
            JFrame frame = new JFrame("Mixarr chrome fixture");
            DesktopTheme.Rail rail = new DesktopTheme.Rail("MIXARR");
            JPanel contents = new JPanel();
            contents.add(DesktopTheme.lcd("Synthetic window fixture", 20));
            DesktopWindow shell = new DesktopWindow(frame, rail, contents);
            frame.setContentPane(shell);
            frame.setMinimumSize(new Dimension(320, 180));
            frame.setBounds(100, 100, 600, 300);
            frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
            frame.setVisible(true);
            frame.validate();
            // Let the window manager finish its initial placement before injecting gestures.
            SecondaryLoop placement = Toolkit.getDefaultToolkit().getSystemEventQueue().createSecondaryLoop();
            Timer settle = new Timer(500, event -> placement.exit());
            settle.setRepeats(false); settle.start(); placement.enter();
            try {
                assert frame.isUndecorated() : "The gold header replaces the system title bar";
                Point location = frame.getLocation();
                drag(rail, 30, 10, 50, 30);
                assert frame.getX() == location.x + 50 && frame.getY() == location.y + 30 : "Gold rails move the window: " + location + " -> " + frame.getBounds();
                Rectangle before = frame.getBounds();
                drag(shell, shell.getWidth() - 1, shell.getHeight() - 1, 70, 40);
                assert frame.getWidth() == before.width + 70 && frame.getHeight() == before.height + 40;
                before = frame.getBounds();
                drag(shell, 1, 1, 5000, 5000);
                assert frame.getSize().equals(frame.getMinimumSize()) : "Resize honors minimum dimensions";
                assert frame.getX() + frame.getWidth() == before.x + before.width;
                assert frame.getY() + frame.getHeight() == before.y + before.height;
                boolean[] closed = {false};
                frame.addWindowListener(new WindowAdapter() {
                    @Override public void windowClosing(WindowEvent event) { closed[0] = true; }
                });
                button(shell, "Close window").doClick();
                assert closed[0] && frame.isDisplayable() : "Close uses the existing playback/tray close policy";
                assert button(shell, "Minimize window") != null;
                assert button(shell, "Maximize or restore window") != null;
                Track track = new Track("sample", "Night signal", "Studio", "After dark", "Audio", "", 186000);
                assert track.actionDetails().equals("3:06  ·  After dark");
                DesktopActions actions = new DesktopActions(frame, "TRACK ACTIONS", track.artist, track.name, track.actionDetails());
                boolean[] queued = {false};
                actions.primary("Play next", () -> queued[0] = true);
                actions.group("LIBRARY");
                actions.row("Add to playlist", () -> { throw new AssertionError("Wrong action"); });
                SwingUtilities.invokeLater(() -> {
                    try { button(actions, "Play next").doClick(); }
                    finally { actions.dispose(); }
                });
                actions.open();
                assert queued[0] && !actions.isShowing();
                if (args.length > 0) {
                    frame.setBounds(100, 100, 780, 250);
                    frame.validate();
                    var picture = new java.awt.image.BufferedImage(frame.getWidth(), frame.getHeight(), java.awt.image.BufferedImage.TYPE_INT_RGB);
                    Graphics2D g = picture.createGraphics();
                    frame.paint(g); g.dispose();
                    javax.imageio.ImageIO.write(picture, "png", Path.of(args[0]).toFile());
                }
            } catch (Exception error) { throw new RuntimeException(error); }
            finally { frame.dispose(); }
        });
        System.out.println("Linux window chrome checks passed: undecorated, rail drag, corner resize, minimum bounds, close policy, window controls");
    }

    private static void drag(Component component, int x, int y, int dx, int dy) {
        Point screen = component.getLocationOnScreen();
        component.dispatchEvent(mouse(component, MouseEvent.MOUSE_PRESSED, x, y, screen.x + x, screen.y + y, MouseEvent.BUTTON1));
        component.dispatchEvent(mouse(component, MouseEvent.MOUSE_DRAGGED, x + dx, y + dy, screen.x + x + dx, screen.y + y + dy, MouseEvent.NOBUTTON));
        component.dispatchEvent(mouse(component, MouseEvent.MOUSE_RELEASED, x + dx, y + dy, screen.x + x + dx, screen.y + y + dy, MouseEvent.BUTTON1));
    }

    private static MouseEvent mouse(Component c, int id, int x, int y, int sx, int sy, int button) {
        return new MouseEvent(c, id, System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, x, y, sx, sy, 1, false, button);
    }

    private static JButton button(Container parent, String name) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JButton button && name.equals(button.getAccessibleContext().getAccessibleName())) return button;
            if (child instanceof Container nested) {
                JButton found = button(nested, name);
                if (found != null) return found;
            }
        }
        return null;
    }
}
