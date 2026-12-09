package dev.sharan.brainrot;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.StateListAnimator;
import android.animation.ValueAnimator;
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
import android.view.animation.PathInterpolator;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/**
 * Shared look for the app's screens, hand-built in the Material 3 style: colours come from the
 * wallpaper (Material You) and follow light or dark mode, one primary colour marks the main action
 * and live state, one radius scale (cards 28, panels 12, controls round), and 48dp tap targets.
 */
abstract class Ui extends Activity {
    // Material 3 roles, read from the system's dynamic palette in onCreate.
    static int BG, CARD, CARD_LINE, SUNK, RAISED, OUTLINE, TEXT, MUTED, FAINT, ACCENT, INK, TONAL, ON_TONAL;
    static boolean LIGHT;

    static final int R_CARD = 28, R_PANEL = 12, R_ROUND = 99;
    static final PathInterpolator EASE = new PathInterpolator(.2f, .8f, .2f, 1f);
    static final PathInterpolator EASE_ENTER = new PathInterpolator(.22f, 1f, .36f, 1f);

    @Override protected void onCreate(android.os.Bundle b) {
        super.onCreate(b);
        loadPalette();
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(BG));
        int bars = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        getWindow().getDecorView().getWindowInsetsController().setSystemBarsAppearance(LIGHT ? bars : 0, bars);
    }

    private void loadPalette() {
        LIGHT = (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                != android.content.res.Configuration.UI_MODE_NIGHT_YES;
        BG = c(android.R.color.system_surface_light, android.R.color.system_surface_dark);
        CARD = c(android.R.color.system_surface_container_light, android.R.color.system_surface_container_dark);
        SUNK = c(android.R.color.system_surface_container_high_light, android.R.color.system_surface_container_high_dark);
        RAISED = c(android.R.color.system_surface_container_highest_light, android.R.color.system_surface_container_highest_dark);
        CARD_LINE = c(android.R.color.system_outline_variant_light, android.R.color.system_outline_variant_dark);
        OUTLINE = c(android.R.color.system_outline_light, android.R.color.system_outline_dark);
        TEXT = c(android.R.color.system_on_surface_light, android.R.color.system_on_surface_dark);
        MUTED = c(android.R.color.system_on_surface_variant_light, android.R.color.system_on_surface_variant_dark);
        FAINT = MUTED;
        ACCENT = c(android.R.color.system_primary_light, android.R.color.system_primary_dark);
        INK = c(android.R.color.system_on_primary_light, android.R.color.system_on_primary_dark);
        TONAL = c(android.R.color.system_secondary_container_light, android.R.color.system_secondary_container_dark);
        ON_TONAL = c(android.R.color.system_on_secondary_container_light, android.R.color.system_on_secondary_container_dark);
    }

    private int c(int light, int dark) { return getColor(LIGHT ? light : dark); }

    /** The press overlay for a ripple: the text colour at low strength, as M3 state layers are. */
    protected static int overlay(int color) { return (color & 0x00FFFFFF) | 0x1F000000; }

    /** A full-screen scrolling column that stays clear of the status bar, nav bar and keyboard. */
    protected LinearLayout scrollingPage(int topPadDp) {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        LinearLayout content = vertical();
        scroll.addView(content);
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
            v.setPadding(0, bars.top, 0, 0);
            content.setPadding(dp(16), dp(topPadDp), dp(16), bars.bottom + dp(28));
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
        t.setLineSpacing(0, sp >= 22 ? 1.1f : 1.3f);
        if (sp >= 22) t.setLetterSpacing(-0.01f);
        return t;
    }

    protected LinearLayout card() {
        LinearLayout c = vertical();
        c.setPadding(dp(18), dp(18), dp(18), dp(18));
        c.setBackground(rounded(CARD, R_CARD, CARD_LINE));
        return c;
    }

    protected TextView cardTitle(String s) {
        return text(s, 20, TEXT, true);
    }

    // ---- buttons: one filled primary, one outlined secondary, one text link ----------------

    /** The one filled button in a view: the main action. */
    protected TextView primaryButton(String label, View.OnClickListener l) {
        TextView b = buttonBase(label, INK);
        b.setBackground(ripple(rounded(ACCENT, R_ROUND, 0), overlay(INK)));
        b.setOnClickListener(l);
        return b;
    }

    protected TextView secondaryButton(String label, View.OnClickListener l) {
        TextView b = buttonBase(label, TEXT);
        b.setBackground(ripple(rounded(Color.TRANSPARENT, R_ROUND, OUTLINE), overlay(TEXT)));
        b.setOnClickListener(l);
        return b;
    }

    protected TextView linkButton(String label, View.OnClickListener l) {
        TextView b = text(label, 15, ACCENT, true);
        b.setMinHeight(dp(48));
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.setPadding(0, 0, dp(8), 0);
        b.setBackground(ripple(null, overlay(ACCENT)));
        b.setOnClickListener(l);
        pressable(b);
        return b;
    }

    private TextView buttonBase(String label, int color) {
        TextView b = text(label, 15, color, true);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(48));
        b.setPadding(dp(22), 0, dp(22), 0);
        pressable(b);
        return b;
    }

    /**
     * A row of M3 segmented buttons: one outlined pill split into segments, the picked one filled
     * with the secondary container and a check. Returns the row; pick(i) is called on a tap.
     */
    protected LinearLayout segmented(String[] labels, int selected, java.util.function.IntConsumer pick) {
        LinearLayout row = horizontal();
        row.setBackground(rounded(Color.TRANSPARENT, R_ROUND, OUTLINE));
        row.setClipToOutline(true);
        row.setDividerDrawable(divider());
        row.setShowDividers(LinearLayout.SHOW_DIVIDER_MIDDLE);
        for (int i = 0; i < labels.length; i++) {
            int idx = i;
            boolean on = i == selected;
            TextView seg = text((on ? "✓ " : "") + labels[i], 14, on ? ON_TONAL : TEXT, true);
            seg.setGravity(Gravity.CENTER);
            seg.setMinHeight(dp(48));
            seg.setSingleLine(true);
            seg.setBackground(ripple(on ? new android.graphics.drawable.ColorDrawable(TONAL) : null, overlay(TEXT)));
            seg.setSelected(on);
            seg.setOnClickListener(v -> pick.accept(idx));
            row.addView(seg, new LinearLayout.LayoutParams(0, dp(48), 1));
        }
        return row;
    }

    private Drawable divider() {
        GradientDrawable d = new GradientDrawable();
        d.setColor(OUTLINE);
        d.setSize(dp(1), 1);
        return d;
    }

    protected Switch toggle(boolean on, android.widget.CompoundButton.OnCheckedChangeListener l) {
        Switch s = new Switch(this);
        s.setChecked(on);
        int[][] states = {{android.R.attr.state_checked}, {}};
        s.setThumbTintList(new ColorStateList(states, new int[]{ACCENT, OUTLINE}));
        s.setTrackTintList(new ColorStateList(states, new int[]{ACCENT, RAISED}));
        s.setMinHeight(dp(48));
        s.setOnCheckedChangeListener(l);
        return s;
    }

    protected View hairline() {
        View v = new View(this);
        v.setBackgroundColor(CARD_LINE);
        v.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(1)));
        return v;
    }

    // ---- motion ------------------------------------------------------------------------

    /** Off when the user turned animations off (Settings > Accessibility > Remove animations). */
    protected boolean motionOn() { return ValueAnimator.areAnimatorsEnabled(); }

    /** Press sinks the control a step (scale .97, 90ms) and lets go in 120ms. */
    protected void pressable(View v) {
        StateListAnimator s = new StateListAnimator();
        s.addState(new int[]{android.R.attr.state_pressed}, scaleTo(v, 0.97f, 90));
        s.addState(new int[]{}, scaleTo(v, 1f, 120));
        v.setStateListAnimator(s);
    }

    private AnimatorSet scaleTo(View v, float to, long ms) {
        AnimatorSet set = new AnimatorSet();
        set.playTogether(ObjectAnimator.ofFloat(v, View.SCALE_X, to), ObjectAnimator.ofFloat(v, View.SCALE_Y, to));
        set.setDuration(ms);
        set.setInterpolator(EASE);
        return set;
    }

    /** The one entrance on opening: fades up 12dp, 520ms, the n-th block 60ms after the one before. */
    protected void enter(View v, int n) {
        if (!motionOn()) return;
        v.setAlpha(0f);
        v.setTranslationY(dp(12));
        v.animate().alpha(1f).translationY(0).setStartDelay(60L * n).setDuration(520)
                .setInterpolator(EASE_ENTER).start();
    }

    // ---- drawables and layout ------------------------------------------------------------

    protected GradientDrawable rounded(int fill, int radiusDp, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(radiusDp));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }

    protected Drawable ripple(Drawable bg, int color) {
        Drawable mask = bg != null ? null : rounded(0xFFFFFFFF, R_PANEL, 0);
        return new RippleDrawable(ColorStateList.valueOf(color), bg, mask);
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

    /** Adds v at its own width (a button that should not stretch). */
    protected void addWrap(LinearLayout parent, View v, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.topMargin = dp(topDp);
        parent.addView(v, lp);
    }

    protected void setEnabled(View v, boolean on) {
        v.setEnabled(on);
        v.setAlpha(on ? 1f : 0.4f);
    }

    /** Opens the first intent that resolves. */
    protected void open(Intent... intents) {
        for (Intent i : intents) {
            try { startActivity(i); return; } catch (ActivityNotFoundException | SecurityException ignored) {}
        }
    }

    protected int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
