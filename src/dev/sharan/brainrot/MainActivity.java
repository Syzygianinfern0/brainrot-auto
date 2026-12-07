package dev.sharan.brainrot;

import android.Manifest;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** The app's main screen. Also opened from Settings > Modes > Brain Rot (auto). */
public class MainActivity extends Ui {
    private LinearLayout content;
    private final BroadcastReceiver modeChanged = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { render(); }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        content = scrollingPage(28);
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

    private void render() {
        View scroller = (View) content.getParent();
        int scroll = scroller.getScrollY();
        content.removeAllViews();
        boolean modes = Core.hasModesAccess(this), usage = Core.hasUsageAccess(this);
        boolean battery = Core.hasBatteryExemption(this);
        boolean notifs = getSystemService(NotificationManager.class).areNotificationsEnabled();
        boolean ready = modes && usage;

        hero();
        autoCard(ready);
        statusCard(ready);
        if (!(modes && usage && battery && notifs)) setupCard(modes, usage, battery, notifs);
        rulesCard();
        howCard();
        historyCard();
        scroller.post(() -> scroller.setScrollY(scroll));
    }

    // ---- cards ---------------------------------------------------------------------------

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
        int m = Core.sleepMinutes(this);
        TextView sub = text("Grayscale after " + m + (m == 1 ? " minute" : " minutes") + " asleep", 15, MUTED, false);
        sub.setGravity(Gravity.CENTER);
        h.addView(sub);
        add(content, h, 0, 24);
    }

    private void autoCard(boolean ready) {
        LinearLayout card = card();
        card.setPadding(dp(20), dp(16), dp(16), dp(16));
        boolean paused = Core.paused(this);
        LinearLayout row = horizontal();
        LinearLayout words = vertical();
        words.addView(text("Automatic", 17, TEXT, true));
        words.addView(text(paused ? "Paused. It won’t turn the mode on by itself."
                : ready ? "Watching for your phone to sleep" : "Starts once setup is done", 13, MUTED, false));
        row.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(toggle(!paused, (v, on) -> { Core.setPaused(this, !on); render(); }));
        card.addView(row);
        add(content, card, 0, 16);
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
            body = Core.paused(this) ? "Automatic is paused. You can still turn it on yourself."
                    : "It turns on by itself once your phone has slept " + Core.sleepMinutes(this) + " min.";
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
        add(content, card, 0, 16);
    }

    private void setupCard(boolean modes, boolean usage, boolean battery, boolean notifs) {
        LinearLayout card = card();
        int done = (modes ? 1 : 0) + (usage ? 1 : 0) + (battery ? 1 : 0) + (notifs ? 1 : 0);
        LinearLayout head = horizontal();
        head.addView(text("Set up", 19, TEXT, true), new LinearLayout.LayoutParams(0, -2, 1));
        head.addView(text(done + " of 4 done", 14, MUTED, false));
        card.addView(head);
        card.addView(progress(done / 4f));

        card.addView(step(modes, "Modes access", "Lets the app switch its mode on",
                v -> open(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))));
        card.addView(step(usage, "Usage access", "Lets it see which apps you used recently",
                v -> open(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, pkgUri()),
                        new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))));
        card.addView(step(battery, "Unrestricted battery", "Keeps the timer on time",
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
            hint.setBackground(rounded(SUNK, 14, 0));
            hint.addView(text("Switch greyed out? Android blocks some settings for apps installed from a file. "
                    + "Open App info, tap ⋮ in the corner, choose “Allow restricted settings”, then try again.",
                    13, MUTED, false));
            View b = textButton("Open App info", v -> open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri())));
            b.setPadding(0, dp(10), 0, 0);
            hint.addView(b);
            add(card, hint, 16, 0);
        }
        add(content, card, 0, 16);
    }

    private void rulesCard() {
        LinearLayout card = card();
        card.addView(text("Rules", 19, TEXT, true));

        card.addView(label("Turn on after the phone has slept for (minutes)"));
        card.addView(choices(Core.SLEEP_CHOICES, Core.sleepMinutes(this), "sleepMin"));

        card.addView(label("Keep it off if I used one of these apps"));
        LinearLayout list = vertical();
        int shown = 0;
        for (String pkg : Core.exceptApps(this)) {
            String name = Core.label(this, pkg);
            if (name == null) continue; // uninstalled
            shown++;
            LinearLayout row = horizontal();
            row.setPadding(0, dp(6), 0, dp(6));
            ImageView icon = new ImageView(this);
            try { icon.setImageDrawable(getPackageManager().getApplicationIcon(pkg)); } catch (Exception ignored) {}
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(28), dp(28));
            ilp.rightMargin = dp(12);
            row.addView(icon, ilp);
            row.addView(text(name, 15, TEXT, false));
            list.addView(row);
        }
        if (shown == 0) list.addView(text("No apps picked, so it always turns on.", 14, MUTED, false));
        card.addView(list);
        View pick = outlineButton(shown == 0 ? "Choose apps" : "Change apps",
                v -> startActivity(new Intent(this, PickerActivity.class)));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-2, -2);
        plp.topMargin = dp(10);
        card.addView(pick, plp);

        card.addView(label("…within this many minutes before it slept"));
        card.addView(choices(Core.WINDOW_CHOICES, Core.windowMinutes(this), "windowMin"));
        add(content, card, 0, 16);
    }

    private void howCard() {
        int m = Core.sleepMinutes(this), w = Core.windowMinutes(this);
        List<String> names = new ArrayList<>();
        for (String pkg : Core.exceptApps(this)) {
            String n = Core.label(this, pkg);
            if (n != null) names.add(n);
        }
        String apps = names.isEmpty() ? null : names.size() == 1 ? names.get(0)
                : String.join(", ", names.subList(0, names.size() - 1)) + " or " + names.get(names.size() - 1);

        LinearLayout card = card();
        card.addView(text("How it works", 19, TEXT, true));
        card.addView(how(1, "Your phone goes to sleep", "Screen off, always-on display, or the charging screen saver."));
        card.addView(how(2, m + (m == 1 ? " minute passes" : " minutes pass"), "Waking the phone before then resets the timer."));
        card.addView(how(3, "The screen turns gray", apps == null ? "Every time."
                : "Unless you used " + apps + " in the " + w + " minutes before it slept."));
        TextView foot = text("It never turns the mode off. That part is up to you.", 13, FAINT, false);
        foot.setPadding(0, dp(16), 0, 0);
        card.addView(foot);
        add(content, card, 0, 16);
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
            // "3:03 PM" today, "Yesterday" / "Dec 6" before that.
            String stamp = DateUtils.isToday(e.time) ? Core.clock(this, e.time)
                    : DateUtils.isToday(e.time + DateUtils.DAY_IN_MILLIS) ? "Yesterday"
                    : DateUtils.formatDateTime(this, e.time, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_ABBREV_MONTH);
            TextView when = text(stamp, 12, FAINT, false);
            when.setPadding(dp(10), 0, 0, 0);
            row.addView(when);
            card.addView(row);
        }
        add(content, card, 0, 0);
    }

    // ---- pieces --------------------------------------------------------------------------

    private TextView label(String s) {
        TextView t = text(s, 14, MUTED, false);
        t.setPadding(0, dp(18), 0, dp(10));
        return t;
    }

    /** A row of equal-width chips; picking one saves it under prefKey. */
    private View choices(int[] values, int current, String prefKey) {
        LinearLayout row = horizontal();
        for (int i = 0; i < values.length; i++) {
            int v = values[i];
            TextView c = chip(String.valueOf(v), v == current, x -> {
                Core.prefs(this).edit().putInt(prefKey, v).apply();
                render();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            if (i > 0) lp.leftMargin = dp(6);
            row.addView(c, lp);
        }
        return row;
    }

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

    // ---- actions -------------------------------------------------------------------------

    private Uri pkgUri() { return Uri.parse("package:" + getPackageName()); }

    private void openModeSettings() {
        String id = Core.ensureRule(this);
        open(new Intent(Settings.ACTION_AUTOMATIC_ZEN_RULE_SETTINGS).putExtra(Settings.EXTRA_AUTOMATIC_ZEN_RULE_ID, id),
                new Intent(Settings.ACTION_ZEN_MODE_PRIORITY_SETTINGS));
    }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        render();
    }
}
