package dev.rewindamp;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.Window;
import android.widget.*;

/** Shared player controls for long-press actions. Close stays visible as the list scrolls. */
final class ActionPanel extends Dialog {
    private final LinearLayout body, buttons;
    private LinearLayout group;

    ActionPanel(Activity owner, String heading, String artist, String title, String details) {
        super(owner);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setCanceledOnTouchOutside(true);
        LinearLayout panel = column();
        panel.setBackground(Retro.bevel(Retro.PANEL, false));
        panel.setPadding(dp(10), dp(4), dp(10), dp(6));
        LinearLayout header = new LinearLayout(owner);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(new Retro.Rail(owner, heading), new LinearLayout.LayoutParams(0, dp(32), 1));
        header.addView(Retro.action(owner, "CLOSE", this::dismiss));
        panel.addView(header);

        ScrollView scroll = new ScrollView(owner);
        body = column();
        scroll.addView(body);
        panel.addView(scroll);
        LinearLayout display = column();
        display.setBackground(Retro.bevel(Retro.LCD, true));
        display.setPadding(dp(12), dp(10), dp(12), dp(10));
        if (!artist.isBlank()) display.addView(line(artist, 12, Retro.WHITE, 1));
        TextView name = line(title, 16, Retro.GREEN, 3);
        name.setPadding(0, dp(4), 0, dp(6));
        display.addView(name);
        if (!details.isBlank()) display.addView(line(details, 12, Retro.GOLD, 2));
        body.addView(display);
        buttons = new LinearLayout(owner);
        body.addView(buttons);

        setContentView(panel);
        Window window = getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        int width = owner.getWindow().getDecorView().getWidth();
        window.setLayout(Math.min(dp(420), width - dp(24)), -2);
    }

    private int dp(int size) { return Retro.dp(getContext(), size); }

    private LinearLayout column() {
        LinearLayout column = new LinearLayout(getContext());
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    private TextView line(String label, int size, int color, int lines) {
        TextView text = new TextView(getContext());
        text.setText(label);
        text.setTypeface(Retro.MONO);
        text.setTextSize(size);
        text.setTextColor(color);
        text.setMaxLines(lines);
        text.setEllipsize(TextUtils.TruncateAt.END);
        return text;
    }

    void primary(String label, Runnable action) {
        Button control = new Retro.MetalButton(getContext(), label);
        control.setTextSize(14);
        control.setOnClickListener(v -> { dismiss(); action.run(); });
        buttons.addView(control, new LinearLayout.LayoutParams(0, dp(50), 1));
    }

    void group(String title) {
        body.addView(new Retro.Rail(getContext(), title), new LinearLayout.LayoutParams(-1, dp(28)));
        group = column();
        group.setBackground(Retro.bevel(Retro.BG, true));
        group.setPadding(dp(2), dp(2), dp(2), dp(2));
        body.addView(group);
    }

    void row(String label, Runnable action) {
        if (group.getChildCount() > 0) Retro.divider(group);
        TextView control = Retro.action(getContext(), label, () -> { dismiss(); action.run(); });
        control.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        control.setTextSize(15);
        control.setTextColor(Retro.WHITE);
        group.addView(control);
    }
}
