package dev.sharan.brainrot;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** The app's one screen. Also opened from Settings > Modes > Brain Rot (auto). */
public class MainActivity extends Activity {
    // Palette, taken from the icon.
    static final int BG = 0xFF110F2B, CARD = 0xFF1C1940, CARD_LINE = 0xFF2B2758;
    static final int TEXT = 0xFFF4F2FF, MUTED = 0xFFA9A6C8, FAINT = 0xFF6F6B99;
    static final int PINK = 0xFFFF7AA8, ORANGE = 0xFFFFB36B, GREEN = 0xFF7BE0A6, GRAY = 0xFF8C8C94;
    static final int INK = 0xFF1A1433;

    private LinearLayout content;
    private final BroadcastReceiver modeChanged = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { render(); }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setClipToPadding(true);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content);
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
            v.setPadding(0, bars.top, 0, 0); // content scrolls under nothing: it stops below the status bar
            content.setPadding(dp(20), dp(28), dp(20), bars.bottom + dp(28));
            return WindowInsets.CONSUMED;
        });
        setContentView(scroll);
        Core.startService(this);
    }

    @Override protected void onResume() {
        super.onResume();
        registerReceiver(modeChanged, new IntentFilter(NotificationManager.ACTION_AUTOMATIC_ZEN_RULE_STATUS_CHANGED),
                Context.RECEIVER_NOT_EXPORTED);
        render();
    }

    @Override protected void onPause() {
        super.onPause();
        unregisterReceiver(modeChanged);
    }

    // ---- screen --------------------------------------------------------------------------

    private void render() {
        content.removeAllViews();
        boolean modes = Core.hasModesAccess(this), usage = Core.hasUsageAccess(this);
        boolean battery = Core.hasBatteryExemption(this);
        boolean notifs = getSystemService(NotificationManager.class).areNotificationsEnabled();
        boolean ready = modes && usage;

        hero();
        statusCard(ready);
        if (!(modes && usage && battery && notifs)) setupCard(modes, usage, battery, notifs);
        howCard();
        historyCard();
    }

    private void hero() {
        LinearLayout h = vertical();
        h.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView icon = new ImageView(this);
        icon.setImageDrawable(getDrawable(R.mipmap.ic_launcher));
        h.addView(icon, new LinearLayout.LayoutParams(dp(92), dp(92)));
        TextView title = text("Brain Rot Auto", 28, TEXT, true);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(14), 0, dp(4));
        h.addView(title);
        TextView sub = text("Grayscale after 5 minutes asleep", 15, MUTED, false);
        sub.setGravity(Gravity.CENTER);
        h.addView(sub);
        add(h, 0, 24);
    }

    private void statusCard(boolean ready) {
        LinearLayout card = card();
        boolean on = ready && Core.isOn(this);

        LinearLayout top = horizontal();
        top.addView(pill(on));
        TextView name = text(Core.RULE_NAME, 14, MUTED, false);
        name.setPadding(dp(12), 0, 0, 0);
        top.addView(name);
        card.addView(top);

        String headline, body;
        if (!ready) {
            headline = "Almost ready";
            body = "Finish the setup below and it starts watching.";
        } else if (on) {
            headline = "Your screen is gray";
            body = "Turn it off whenever you need color, here or from Quick Settings.";
        } else {
            headline = "Off right now";
            body = "It turns on by itself once your phone has slept 5 minutes.";
        }
        TextView hl = text(headline, 24, TEXT, true);
        hl.setPadding(0, dp(16), 0, dp(6));
        card.addView(hl);
        card.addView(text(body, 15, MUTED, false));

        LinearLayout buttons = horizontal();
        buttons.setPadding(0, dp(20), 0, 0);
        if (on) {
            buttons.addView(outlineButton("Turn off", v -> {
                Core.deactivate(this);
                Core.log(this, "off", "Turned off from the app");
                render();
            }));
        } else {
            View b = gradientButton("Turn on now", v -> {
                if (Core.activate(this)) Core.log(this, "on", "Turned on from the app");
                render();
            });
            setEnabled(b, ready);
            buttons.addView(b);
        }
        View settings = textButton("Mode settings", v -> openModeSettings());
        setEnabled(settings, ready);
        buttons.addView(settings);
        card.addView(buttons);
        add(card, 0, 16);
    }

    private void setupCard(boolean modes, boolean usage, boolean battery, boolean notifs) {
        LinearLayout card = card();
        int done = (modes ? 1 : 0) + (usage ? 1 : 0) + (battery ? 1 : 0) + (notifs ? 1 : 0);
        LinearLayout head = horizontal();
        TextView t = text("Set up", 19, TEXT, true);
        head.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        head.addView(text(done + " of 4 done", 14, MUTED, false));
        card.addView(head);
        card.addView(progress(done / 4f));

        card.addView(step(modes, "Modes access", "Lets the app switch its mode on",
                v -> open(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))));
        card.addView(step(usage, "Usage access", "Lets it see whether you used Google Maps",
                v -> open(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, pkgUri()),
                        new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))));
        card.addView(step(battery, "Unrestricted battery", "Keeps the 5-minute timer on time",
                v -> open(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkgUri()))));
        card.addView(step(notifs, "Notifications", "Optional. A quiet “watching” notification",
                v -> {
                    if (shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
                            || !getSharedPreferences("ui", 0).getBoolean("askedNotif", false)) {
                        getSharedPreferences("ui", 0).edit().putBoolean("askedNotif", true).apply();
                        requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
                    } else {
                        open(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
                    }
                }));

        if (!modes || !usage) {
            LinearLayout hint = vertical();
            hint.setPadding(dp(14), dp(12), dp(14), dp(12));
            hint.setBackground(rounded(0xFF15132F, 14, 0));
            hint.addView(text("Switch greyed out? Android blocks some settings for apps installed from a file. "
                    + "Open App info, tap ⋮ in the corner, choose “Allow restricted settings”, then try again.",
                    13, MUTED, false));
            View b = textButton("Open App info", v -> open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri())));
            b.setPadding(0, dp(10), 0, 0);
            hint.addView(b);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = dp(16);
            card.addView(hint, lp);
        }
        add(card, 0, 16);
    }

    private void howCard() {
        LinearLayout card = card();
        card.addView(text("How it works", 19, TEXT, true));
        card.addView(how(1, "Your phone goes to sleep", "Screen off, always-on display, or the charging screen saver."));
        card.addView(how(2, "5 minutes pass", "Waking the phone before then resets the timer."));
        card.addView(how(3, "The screen turns gray", "Unless you used Google Maps in the 15 minutes before it slept."));
        TextView foot = text("It never turns the mode off. That part is up to you.", 13, FAINT, false);
        foot.setPadding(0, dp(16), 0, 0);
        card.addView(foot);
        add(card, 0, 16);
    }

    private void historyCard() {
        LinearLayout card = card();
        card.addView(text("Recent", 19, TEXT, true));
        List<Core.Event> events = Core.events(this, 8);
        if (events.isEmpty()) {
            TextView t = text("Nothing yet. Check back after your phone has slept.", 14, MUTED, false);
            t.setPadding(0, dp(12), 0, 0);
            card.addView(t);
        }
        for (Core.Event e : events) {
            LinearLayout row = horizontal();
            row.setPadding(0, dp(14), 0, 0);
            int color = e.kind.equals("on") ? PINK : e.kind.equals("skip") ? ORANGE
                    : e.kind.equals("off") ? GRAY : 0xFF9C95FF;
            View dot = new View(this);
            dot.setBackground(rounded(color, 99, 0));
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(8), dp(8));
            dlp.rightMargin = dp(12);
            row.addView(dot, dlp);
            row.addView(text(e.text, 14, TEXT, false), new LinearLayout.LayoutParams(0, -2, 1));
            TextView when = text(DateUtils.getRelativeDateTimeString(this, e.time, DateUtils.MINUTE_IN_MILLIS,
                    DateUtils.WEEK_IN_MILLIS, DateUtils.FORMAT_ABBREV_ALL).toString(), 12, FAINT, false);
            when.setPadding(dp(10), 0, 0, 0);
            row.addView(when);
            card.addView(row);
        }
        add(card, 0, 0);
    }

    // ---- pieces --------------------------------------------------------------------------

    private View pill(boolean on) {
        TextView p = text(on ? "●  ON" : "○  OFF", 12, on ? INK : MUTED, true);
        p.setLetterSpacing(0.08f);
        p.setPadding(dp(12), dp(5), dp(12), dp(5));
        if (on) p.setBackground(gradient(99));
        else p.setBackground(rounded(Color.TRANSPARENT, 99, CARD_LINE));
        return p;
    }

    private View step(boolean done, String title, String sub, View.OnClickListener allow) {
        LinearLayout row = horizontal();
        row.setPadding(0, dp(16), 0, 0);
        TextView mark = text(done ? "✓" : "", 14, INK, true);
        mark.setGravity(Gravity.CENTER);
        mark.setBackground(done ? rounded(GREEN, 99, 0) : rounded(Color.TRANSPARENT, 99, FAINT));
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(dp(26), dp(26));
        mlp.rightMargin = dp(14);
        row.addView(mark, mlp);
        LinearLayout words = vertical();
        words.addView(text(title, 16, done ? MUTED : TEXT, true));
        words.addView(text(sub, 13, done ? FAINT : MUTED, false));
        row.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        if (!done) row.addView(smallButton("Allow", allow));
        return row;
    }

    private View how(int n, String title, String sub) {
        LinearLayout row = horizontal();
        row.setGravity(Gravity.TOP);
        row.setPadding(0, dp(16), 0, 0);
        TextView num = text(String.valueOf(n), 13, ORANGE, true);
        num.setGravity(Gravity.CENTER);
        num.setBackground(rounded(0xFF2A2453, 99, 0));
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(dp(26), dp(26));
        nlp.rightMargin = dp(14);
        row.addView(num, nlp);
        LinearLayout words = vertical();
        words.addView(text(title, 16, TEXT, true));
        words.addView(text(sub, 13, MUTED, false));
        row.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        return row;
    }

    private View progress(float f) {
        FrameLayout track = new FrameLayout(this);
        track.setBackground(rounded(0xFF2A2453, 99, 0));
        View fill = new View(this);
        fill.setBackground(gradient(99));
        track.addView(fill, new FrameLayout.LayoutParams(0, -1));
        track.post(() -> {
            ViewGroup.LayoutParams lp = fill.getLayoutParams();
            lp.width = Math.max(dp(6), (int) (track.getWidth() * f));
            fill.setLayoutParams(lp);
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(6));
        lp.topMargin = dp(12);
        track.setLayoutParams(lp);
        return track;
    }

    private View gradientButton(String label, View.OnClickListener l) {
        TextView b = text(label, 15, INK, true);
        b.setPadding(dp(22), dp(12), dp(22), dp(12));
        b.setBackground(ripple(gradient(99)));
        b.setOnClickListener(l);
        return b;
    }

    private View outlineButton(String label, View.OnClickListener l) {
        TextView b = text(label, 15, TEXT, true);
        b.setPadding(dp(22), dp(12), dp(22), dp(12));
        b.setBackground(ripple(rounded(Color.TRANSPARENT, 99, 0xFF4A4580)));
        b.setOnClickListener(l);
        return b;
    }

    private View smallButton(String label, View.OnClickListener l) {
        TextView b = text(label, 14, INK, true);
        b.setPadding(dp(16), dp(8), dp(16), dp(8));
        b.setBackground(ripple(gradient(99)));
        b.setOnClickListener(l);
        return b;
    }

    private View textButton(String label, View.OnClickListener l) {
        TextView b = text(label, 15, ORANGE, true);
        b.setPadding(dp(18), dp(12), dp(10), dp(12));
        b.setOnClickListener(l);
        return b;
    }

    private LinearLayout card() {
        LinearLayout c = vertical();
        c.setPadding(dp(20), dp(20), dp(20), dp(22));
        c.setBackground(rounded(CARD, 24, CARD_LINE));
        return c;
    }

    private GradientDrawable gradient(int radiusDp) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{PINK, ORANGE});
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private GradientDrawable rounded(int fill, int radiusDp, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(radiusDp));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }

    private Drawable ripple(Drawable bg) {
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), bg, null);
    }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(Typeface.create(bold ? "google-sans-medium" : "google-sans-text", Typeface.NORMAL));
        if (bold && t.getTypeface() == Typeface.DEFAULT) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    private LinearLayout vertical() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout horizontal() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private void add(View v, int topDp, int bottomDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(topDp);
        lp.bottomMargin = dp(bottomDp);
        content.addView(v, lp);
    }

    private void setEnabled(View v, boolean on) {
        v.setEnabled(on);
        v.setAlpha(on ? 1f : 0.35f);
    }

    // ---- actions -------------------------------------------------------------------------

    private Uri pkgUri() { return Uri.parse("package:" + getPackageName()); }

    /** Opens the first intent that resolves. */
    private void open(Intent... intents) {
        for (Intent i : intents) {
            try { startActivity(i); return; } catch (ActivityNotFoundException | SecurityException ignored) {}
        }
    }

    private void openModeSettings() {
        String id = Core.ensureRule(this);
        open(new Intent(Settings.ACTION_AUTOMATIC_ZEN_RULE_SETTINGS).putExtra(Settings.EXTRA_AUTOMATIC_ZEN_RULE_ID, id),
                new Intent(Settings.ACTION_ZEN_MODE_PRIORITY_SETTINGS));
    }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        render();
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
