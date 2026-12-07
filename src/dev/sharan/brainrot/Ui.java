package dev.sharan.brainrot;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/** Shared look for the app's screens: palette and small view builders. */
abstract class Ui extends Activity {
    // Palette, taken from the icon.
    static final int BG = 0xFF110F2B, CARD = 0xFF1C1940, CARD_LINE = 0xFF2B2758, SUNK = 0xFF15132F;
    static final int TEXT = 0xFFF4F2FF, MUTED = 0xFFA9A6C8, FAINT = 0xFF6F6B99;
    static final int PINK = 0xFFFF7AA8, ORANGE = 0xFFFFB36B, GREEN = 0xFF7BE0A6, GRAY = 0xFF8C8C94;
    static final int INK = 0xFF1A1433, OUTLINE = 0xFF4A4580;

    /** A full-screen scrolling column that stays clear of the status bar, nav bar and keyboard. */
    protected LinearLayout scrollingPage(int topPadDp) {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        LinearLayout content = vertical();
        scroll.addView(content);
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
            v.setPadding(0, bars.top, 0, 0);
            content.setPadding(dp(20), dp(topPadDp), dp(20), bars.bottom + dp(28));
            return WindowInsets.CONSUMED;
        });
        setContentView(scroll);
        return content;
    }

    protected TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(Typeface.create(bold ? "google-sans-medium" : "google-sans-text", Typeface.NORMAL));
        if (bold && t.getTypeface() == Typeface.DEFAULT) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    protected LinearLayout card() {
        LinearLayout c = vertical();
        c.setPadding(dp(20), dp(20), dp(20), dp(22));
        c.setBackground(rounded(CARD, 24, CARD_LINE));
        return c;
    }

    protected View gradientButton(String label, View.OnClickListener l) {
        TextView b = text(label, 15, INK, true);
        b.setPadding(dp(22), dp(12), dp(22), dp(12));
        b.setBackground(ripple(gradient(99)));
        b.setOnClickListener(l);
        return b;
    }

    protected View outlineButton(String label, View.OnClickListener l) {
        TextView b = text(label, 15, TEXT, true);
        b.setPadding(dp(22), dp(12), dp(22), dp(12));
        b.setBackground(ripple(rounded(Color.TRANSPARENT, 99, OUTLINE)));
        b.setOnClickListener(l);
        return b;
    }

    protected View smallButton(String label, View.OnClickListener l) {
        TextView b = text(label, 14, INK, true);
        b.setPadding(dp(16), dp(8), dp(16), dp(8));
        b.setBackground(ripple(gradient(99)));
        b.setOnClickListener(l);
        return b;
    }

    protected View textButton(String label, View.OnClickListener l) {
        TextView b = text(label, 15, ORANGE, true);
        b.setPadding(dp(18), dp(12), dp(10), dp(12));
        b.setOnClickListener(l);
        return b;
    }

    /** A pill-shaped choice; selected ones get the gradient. */
    protected TextView chip(String label, boolean selected, View.OnClickListener l) {
        TextView b = text(label, 14, selected ? INK : TEXT, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(14), dp(8), dp(14), dp(8));
        b.setBackground(ripple(selected ? gradient(99) : rounded(Color.TRANSPARENT, 99, OUTLINE)));
        b.setOnClickListener(l);
        return b;
    }

    protected Switch toggle(boolean on, android.widget.CompoundButton.OnCheckedChangeListener l) {
        Switch s = new Switch(this);
        s.setChecked(on);
        int[][] states = {{android.R.attr.state_checked}, {}};
        s.setThumbTintList(new ColorStateList(states, new int[]{0xFFFFFFFF, MUTED}));
        s.setTrackTintList(new ColorStateList(states, new int[]{PINK, 0xFF3A3570}));
        s.setOnCheckedChangeListener(l);
        return s;
    }

    protected GradientDrawable gradient(int radiusDp) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{PINK, ORANGE});
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    protected GradientDrawable rounded(int fill, int radiusDp, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(radiusDp));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }

    protected Drawable ripple(Drawable bg) {
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), bg, null);
    }

    protected LinearLayout vertical() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    protected LinearLayout horizontal() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    protected void add(LinearLayout parent, View v, int topDp, int bottomDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(topDp);
        lp.bottomMargin = dp(bottomDp);
        parent.addView(v, lp);
    }

    protected void setEnabled(View v, boolean on) {
        v.setEnabled(on);
        v.setAlpha(on ? 1f : 0.35f);
    }

    /** Opens the first intent that resolves. */
    protected void open(Intent... intents) {
        for (Intent i : intents) {
            try { startActivity(i); return; } catch (ActivityNotFoundException | SecurityException ignored) {}
        }
    }

    protected int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
