package dev.rewindamp;

import java.awt.*;
import java.awt.event.*;
import javax.swing.*;

/** The skin's title rails are the window chrome, on both the player and sign-in screens. */
final class DesktopWindow extends JPanel {
    private static final int EDGE = 5;
    private final JFrame frame;
    private Point pressed;
    private Rectangle original;
    private int resizing;

    DesktopWindow(JFrame frame, DesktopTheme.Rail rail, JComponent contents) {
        super(new BorderLayout(0, 4));
        this.frame = frame;
        frame.setUndecorated(true);
        setBackground(DesktopTheme.BG);
        setBorder(BorderFactory.createCompoundBorder(DesktopTheme.bevel(false),
            BorderFactory.createEmptyBorder(EDGE - 2, EDGE - 2, EDGE - 2, EDGE - 2)));
        JPanel title = new JPanel(new BorderLayout());
        title.add(rail);
        JPanel buttons = new JPanel(new GridLayout(1, 3, 3, 0));
        buttons.add(control("−", "Minimize window", () -> frame.setExtendedState(frame.getExtendedState() | Frame.ICONIFIED)));
        buttons.add(control("□", "Maximize or restore window", this::toggleMaximized));
        buttons.add(control("×", "Close window", () -> frame.dispatchEvent(new WindowEvent(frame, WindowEvent.WINDOW_CLOSING))));
        title.add(buttons, BorderLayout.EAST);
        add(title, BorderLayout.NORTH);
        add(contents);
        rail.setToolTipText("Drag to move · Double-click to maximize or restore");
        MouseAdapter move = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent event) {
                if (!SwingUtilities.isLeftMouseButton(event)) return;
                pressed = event.getLocationOnScreen();
                original = frame.getBounds();
            }
            @Override public void mouseDragged(MouseEvent event) {
                if (pressed == null || maximized()) return;
                Point current = event.getLocationOnScreen();
                frame.setLocation(original.x + current.x - pressed.x, original.y + current.y - pressed.y);
            }
            @Override public void mouseReleased(MouseEvent event) { pressed = null; }
            @Override public void mouseClicked(MouseEvent event) {
                if (SwingUtilities.isLeftMouseButton(event) && event.getClickCount() == 2) toggleMaximized();
            }
        };
        rail.addMouseListener(move);
        rail.addMouseMotionListener(move);
        MouseAdapter resize = new MouseAdapter() {
            @Override public void mouseMoved(MouseEvent event) {
                setCursor(Cursor.getPredefinedCursor(cursor(edges(event.getPoint()))));
            }
            @Override public void mouseExited(MouseEvent event) { if (resizing == 0) setCursor(Cursor.getDefaultCursor()); }
            @Override public void mousePressed(MouseEvent event) {
                if (!SwingUtilities.isLeftMouseButton(event)) return;
                resizing = edges(event.getPoint());
                pressed = event.getLocationOnScreen();
                original = frame.getBounds();
            }
            @Override public void mouseDragged(MouseEvent event) {
                if (resizing == 0 || pressed == null) return;
                Point current = event.getLocationOnScreen();
                int dx = current.x - pressed.x, dy = current.y - pressed.y;
                int left = original.x, top = original.y, right = left + original.width, bottom = top + original.height;
                Dimension minimum = frame.getMinimumSize();
                if ((resizing & 1) != 0) left = Math.min(left + dx, right - minimum.width);
                if ((resizing & 2) != 0) right = Math.max(right + dx, left + minimum.width);
                if ((resizing & 4) != 0) top = Math.min(top + dy, bottom - minimum.height);
                if ((resizing & 8) != 0) bottom = Math.max(bottom + dy, top + minimum.height);
                frame.setBounds(left, top, right - left, bottom - top);
            }
            @Override public void mouseReleased(MouseEvent event) { resizing = 0; pressed = null; }
        };
        addMouseListener(resize);
        addMouseMotionListener(resize);
    }

    private JButton control(String caption, String name, Runnable action) {
        JButton button = DesktopTheme.metal(caption, name, action);
        button.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));
        button.setPreferredSize(new Dimension(27, 23));
        return button;
    }

    private boolean maximized() { return (frame.getExtendedState() & Frame.MAXIMIZED_BOTH) != 0; }

    private void toggleMaximized() {
        frame.setExtendedState(maximized() ? Frame.NORMAL : Frame.MAXIMIZED_BOTH);
    }

    private int edges(Point point) {
        if (maximized() || !frame.isResizable()) return 0;
        return (point.x < EDGE ? 1 : point.x >= getWidth() - EDGE ? 2 : 0)
            | (point.y < EDGE ? 4 : point.y >= getHeight() - EDGE ? 8 : 0);
    }

    private static int cursor(int edge) {
        return switch (edge) {
            case 1 -> Cursor.W_RESIZE_CURSOR;
            case 2 -> Cursor.E_RESIZE_CURSOR;
            case 4 -> Cursor.N_RESIZE_CURSOR;
            case 8 -> Cursor.S_RESIZE_CURSOR;
            case 5 -> Cursor.NW_RESIZE_CURSOR;
            case 6 -> Cursor.NE_RESIZE_CURSOR;
            case 9 -> Cursor.SW_RESIZE_CURSOR;
            case 10 -> Cursor.SE_RESIZE_CURSOR;
            default -> Cursor.DEFAULT_CURSOR;
        };
    }
}
