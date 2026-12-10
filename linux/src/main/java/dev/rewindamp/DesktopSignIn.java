package dev.rewindamp;

import static dev.rewindamp.DesktopTheme.*;
import java.awt.BorderLayout;
import java.awt.GridBagLayout;
import java.util.Arrays;
import java.util.function.Consumer;
import javax.swing.*;

/** Signed-out entry screen; playback controls belong to the connected player. */
final class DesktopSignIn extends JPanel {
    final JTextField server;
    final JTextField user = new JTextField(28);
    final JPasswordField password = new JPasswordField(28);
    final JButton submit, demo;
    private final JLabel message = new JLabel(" ");

    DesktopSignIn(String address, Consumer<DesktopApp.Login> signIn, Runnable openDemo) {
        super(new GridBagLayout());
        setBackground(BG);
        server = new JTextField(address, 28);
        password.setBorder(server.getBorder());
        submit = button("Sign in to Mixarr", () -> {
            char[] secret = password.getPassword();
            try {
                if (server.getText().isBlank() || user.getText().isBlank() || secret.length == 0) {
                    message("Enter your server address, username and password.");
                    return;
                }
                signIn.accept(new DesktopApp.Login(server.getText().trim(), user.getText().trim(), new String(secret)));
                password.setText("");
            } finally { Arrays.fill(secret, '\0'); }
        });
        demo = button("Try Demo", openDemo);
        for (JTextField field : new JTextField[]{server, user, password}) field.addActionListener(event -> submit.doClick());
        JPanel fields = column(new JLabel("Sign in to listen to your music and podcasts."), Box.createVerticalStrut(16),
            label("Server address", server), server, Box.createVerticalStrut(10), label("Username", user), user,
            Box.createVerticalStrut(10), label("Password", password), password, Box.createVerticalStrut(16),
            submit, Box.createVerticalStrut(10), message, Box.createVerticalStrut(10), demo);
        for (java.awt.Component item : fields.getComponents())
            if (item instanceof JComponent component) component.setAlignmentX(LEFT_ALIGNMENT);
        fields.setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));
        JPanel card = new JPanel(new BorderLayout());
        card.add(panel("SIGN IN TO MIXARR", fields));
        add(card);
    }

    private static JLabel label(String text, JComponent field) {
        JLabel label = new JLabel(text);
        label.setLabelFor(field);
        field.getAccessibleContext().setAccessibleName(text);
        return label;
    }

    void busy(boolean busy) {
        for (JComponent field : new JComponent[]{server, user, password, submit, demo}) field.setEnabled(!busy);
    }

    void message(String text) { message.setText(text == null || text.isBlank() ? " " : text); }
}
