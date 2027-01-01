package dev.rewindamp;

import static dev.rewindamp.DesktopTheme.*;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.event.KeyEvent;
import javax.swing.*;

final class DesktopActions extends JDialog {
    private final JPanel body = new JPanel();
    private final JPanel buttons = new JPanel(new java.awt.GridLayout(1, 0, 6, 0));
    private JPanel rows;

    DesktopActions(JFrame frame, String heading, String artist, String title, String details) {
        super(frame, heading, true);
        setUndecorated(true);
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        JPanel panel = new JPanel(new BorderLayout(0, 6));
        panel.setBorder(BorderFactory.createCompoundBorder(bevel(false), BorderFactory.createEmptyBorder(8, 10, 10, 10)));
        JPanel header = new JPanel(new BorderLayout(8, 0));
        header.add(new Rail(heading));
        header.add(button("Close", this::dispose), BorderLayout.EAST);
        panel.add(header, BorderLayout.NORTH);

        JPanel display = new JPanel(new java.awt.GridLayout(0, 1, 0, 3));
        display.setBackground(LCD);
        display.setBorder(BorderFactory.createCompoundBorder(bevel(true), BorderFactory.createEmptyBorder(9, 12, 9, 12)));
        if (!artist.isBlank()) {
            JLabel show = lcd(artist, 13);
            show.setForeground(INK);
            display.add(show);
        }
        JLabel name = lcd(title, 16);
        display.add(name);
        JLabel state = lcd(details, 13);
        state.setForeground(GOLD);
        if (!details.isBlank()) display.add(state);

        JPanel top = new JPanel(new BorderLayout(0, 6));
        top.add(display);
        top.add(buttons, BorderLayout.SOUTH);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        JScrollPane scroll = new JScrollPane(body, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        JPanel content = new JPanel(new BorderLayout(0, 4));
        content.add(top, BorderLayout.NORTH);
        content.add(scroll);
        panel.add(content);
        setContentPane(panel);
        getRootPane().registerKeyboardAction(e -> dispose(),
            KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    void open() {
        pack();
        int limit = Math.min(getGraphicsConfiguration().getBounds().height - 80, 700);
        setSize(410, Math.min(getHeight(), limit));
        setLocationRelativeTo(getOwner());
        setVisible(true);
    }

    void primary(String label, Runnable action) {
        buttons.add(button(label, () -> { dispose(); action.run(); }));
    }

    void group(String title) {
        Rail rail = new Rail(title);
        rail.setAlignmentX(Component.CENTER_ALIGNMENT);
        rail.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        body.add(rail);
        rows = new JPanel(new java.awt.GridLayout(0, 1, 0, 1));
        rows.setBorder(bevel(true));
        body.add(rows);
    }

    JButton row(String label, Runnable action) {
        JButton row = new JButton(label);
        row.setHorizontalAlignment(SwingConstants.LEFT);
        row.setBackground(BG);
        row.setForeground(INK);
        row.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        row.addActionListener(e -> { dispose(); action.run(); });
        row.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override public void focusGained(java.awt.event.FocusEvent e) {
                row.scrollRectToVisible(new java.awt.Rectangle(row.getSize()));
            }
        });
        rows.add(row);
        return row;
    }
}
