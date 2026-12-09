package dev.sharan.brainrot;

import android.Manifest;
import android.animation.ValueAnimator;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** The app's main screen. Also opened from Settings > Modes > Brain Rot (auto). */
public class MainActivity extends Ui {
    private LinearLayout content;
    private boolean entered;
    private Boolean shownGray; // what the status picture showed last render, to animate the change
    private final BroadcastReceiver modeChanged = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { render(); }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        content = scrollingPage(12);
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
        boolean setupDone = modes && usage && battery && notifs;

        header();
        stateCard(ready, (modes ? 0 : 1) + (usage ? 0 : 1), !setupDone);
        if (!setupDone) setupCard(modes, usage, battery, notifs);
        rulesCard(ready);
        historyCard();

        if (!entered) {
            entered = true;
            for (int i = 0; i < Math.min(3, content.getChildCount()); i++) enter(content.getChildAt(i), i);
        }
        scroller.post(() -> scroller.setScrollY(scroll));
    }

    // ---- header and status ---------------------------------------------------------------

    private void header() {
        LinearLayout h = horizontal();
        h.setMinimumHeight(dp(56));
        ImageView icon = new ImageView(this);
        icon.setImageDrawable(getDrawable(R.mipmap.ic_launcher));
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(36), dp(36));
        ilp.rightMargin = dp(12);
        h.addView(icon, ilp);
        h.addView(text("Brain Rot Auto", 18, TEXT, true));
        add(content, h, 0, 8);
    }

    /** What the phone is doing now, the switch for automatic, and the one thing to do about it. */
    private void stateCard(boolean ready, int missing, boolean setupShowing) {
        LinearLayout card = card();
        card.setPadding(dp(20), dp(20), dp(20), dp(8));
        boolean gray = ready && Core.isOn(this);
        boolean paused = Core.paused(this);
        int m = Core.sleepMinutes(this);

        LinearLayout top = horizontal();
        top.setGravity(Gravity.TOP);
        LinearLayout words = vertical();
        TextView kicker = text("Right now", 13, MUTED, true);
        words.addView(kicker);
        String headline = !ready ? "Not set up yet" : gray ? "Your screen is gray" : "Color is on";
        TextView hl = text(headline, 28, TEXT, true);
        hl.setPadding(0, dp(4), dp(8), 0);
        hl.setAccessibilityHeading(true);
        words.addView(hl);
        top.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(statusPicture(gray), new LinearLayout.LayoutParams(dp(64), dp(64)));
        card.addView(top);

        String body;
        if (!ready) body = missing == 1 ? "Allow the permission below and it starts watching."
                : "Allow the " + missing + " permissions below and it starts watching.";
        else if (gray) body = "It stays gray until you turn it off, here or in Quick Settings.";
        else if (paused) body = "Automatic is paused, so it turns gray only when you tap the button.";
        else body = "It turns gray once your phone has slept for " + minutes(m) + ".";
        TextView b = text(body, 16, MUTED, false);
        b.setPadding(0, dp(10), 0, 0);
        card.addView(b);

        if (ready) {
            View.OnClickListener grayNow = v -> {
                if (Core.activate(this)) Core.log(this, "on", "Turned on from the app");
                v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                render();
            };
            TextView action;
            if (gray) action = primaryButton("Turn color back on", v -> {
                Core.deactivate(this);
                Core.log(this, "off", "Turned off from the app");
                v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                render();
            });
            // While setup is still showing, its next step holds the one filled button.
            else action = setupShowing ? secondaryButton("Turn gray now", grayNow) : primaryButton("Turn gray now", grayNow);
            add(card, action, 18, 4);
        }

        add(card, hairline(), 14, 0);
        LinearLayout row = horizontal();
        row.setMinimumHeight(dp(64));
        LinearLayout rw = vertical();
        rw.addView(text("Automatic", 16, TEXT, true));
        rw.addView(text(paused ? "Paused until you switch it back on" : !ready ? "Starts once setup is done" : "Turns gray by itself after sleep", 14, MUTED, false));
        row.addView(rw, new LinearLayout.LayoutParams(0, -2, 1));
        Switch s = toggle(!paused, (v, on) -> {
            Core.setPaused(this, !on);
            v.performHapticFeedback(on ? HapticFeedbackConstants.TOGGLE_ON : HapticFeedbackConstants.TOGGLE_OFF);
            render();
        });
        s.setContentDescription("Automatic");
        row.addView(s);
        row.setOnClickListener(v -> s.toggle()); // the whole row is the target, not just the switch
        row.setBackground(ripple(null, overlay(TEXT)));
        card.addView(row);
        add(content, card, 0, 12);
    }

    /** The app's own icon, drained of colour while the screen is gray. */
    private View statusPicture(boolean gray) {
        ImageView icon = new ImageView(this);
        icon.setImageDrawable(getDrawable(R.mipmap.ic_launcher));
        icon.setContentDescription(gray ? "Gray" : "In color");
        float to = gray ? 0f : 1f;
        boolean changed = shownGray != null && shownGray != gray;
        shownGray = gray;
        if (changed && motionOn()) {
            ValueAnimator a = ValueAnimator.ofFloat(1f - to, to);
            a.setDuration(700);
            a.setInterpolator(EASE_ENTER);
            a.addUpdateListener(x -> saturate(icon, (float) x.getAnimatedValue()));
            saturate(icon, 1f - to);
            a.start();
        } else {
            saturate(icon, to);
        }
        return icon;
    }

    private static void saturate(ImageView v, float s) {
        ColorMatrix cm = new ColorMatrix();
        cm.setSaturation(s);
        v.setColorFilter(new ColorMatrixColorFilter(cm));
    }

    // ---- setup -----------------------------------------------------------------------------

    private void setupCard(boolean modes, boolean usage, boolean battery, boolean notifs) {
        LinearLayout card = card();
        int done = (modes ? 1 : 0) + (usage ? 1 : 0) + (battery ? 1 : 0) + (notifs ? 1 : 0);
        LinearLayout head = horizontal();
        TextView title = cardTitle("Setup");
        title.setAccessibilityHeading(true);
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        head.addView(text(done + " of 4 done", 14, MUTED, false));
        card.addView(head);
        card.addView(progress(done / 4f));

        // The first step still to do gets the filled button; the rest are outlined.
        String next = !modes ? "modes" : !usage ? "usage" : !battery ? "battery" : "notifs";
        card.addView(step(modes, next.equals("modes"), "Modes access", "Lets the app switch its mode on",
                v -> open(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))));
        card.addView(step(usage, next.equals("usage"), "Usage access", "Lets it see which apps you used recently",
                v -> open(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, pkgUri()),
                        new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))));
        card.addView(step(battery, next.equals("battery"), "Unrestricted battery", "Keeps the timer on time",
                v -> open(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkgUri()))));
        card.addView(step(notifs, next.equals("notifs"), "Notifications", "Optional. A quiet “watching” notification",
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
            add(card, hairline(), 18, 0);
            TextView hint = text("Switch greyed out? Android blocks some settings for apps installed from a file. "
                    + "In App info, tap ⋮ in the corner, choose “Allow restricted settings”, then try again.",
                    14, MUTED, false);
            hint.setPadding(0, dp(14), 0, 0);
            card.addView(hint);
            addWrap(card, linkButton("Open App info",
                    v -> open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri()))), 2);
        }
        add(content, card, 0, 12);
    }

    private View step(boolean done, boolean isNext, String title, String sub, View.OnClickListener allow) {
        LinearLayout row = horizontal();
        row.setMinimumHeight(dp(64));
        row.setPadding(0, dp(8), 0, 0);
        TextView mark = text(done ? "✓" : "", 14, INK, true);
        mark.setGravity(Gravity.CENTER);
        mark.setBackground(done ? rounded(MUTED, R_ROUND, 0) : rounded(0, R_ROUND, OUTLINE));
        mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(dp(24), dp(24));
        mlp.rightMargin = dp(14);
        row.addView(mark, mlp);
        LinearLayout words = vertical();
        words.addView(text(title, 16, done ? MUTED : TEXT, true));
        words.addView(text(done ? "Done" : sub, 14, done ? FAINT : MUTED, false));
        row.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        if (!done) {
            TextView b = isNext ? primaryButton("Allow", allow) : secondaryButton("Allow", allow);
            b.setPadding(dp(18), 0, dp(18), 0);
            b.setContentDescription("Allow " + title);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-2, -2);
            blp.leftMargin = dp(10);
            row.addView(b, blp);
        }
        return row;
    }

    private View progress(float f) {
        FrameLayout track = new FrameLayout(this);
        track.setBackground(rounded(RAISED, R_ROUND, 0));
        View fill = new View(this);
        fill.setBackground(rounded(ACCENT, R_ROUND, 0));
        track.addView(fill, new FrameLayout.LayoutParams(0, -1));
        track.post(() -> {
            ViewGroup.LayoutParams lp = fill.getLayoutParams();
            lp.width = Math.max(dp(4), (int) (track.getWidth() * f));
            fill.setLayoutParams(lp);
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(4));
        lp.topMargin = dp(12);
        lp.bottomMargin = dp(4);
        track.setLayoutParams(lp);
        return track;
    }

    // ---- rules, as the steps they act on -------------------------------------------------

    /** A section on the page ground: no card, just its heading, so the page stays one box deep. */
    private LinearLayout section(String heading) {
        LinearLayout sec = vertical();
        sec.setPadding(dp(4), 0, dp(4), 0);
        TextView t = text(heading, 22, TEXT, false);
        t.setAccessibilityHeading(true);
        sec.addView(t);
        add(content, sec, 20, 8);
        return sec;
    }

    private void rulesCard(boolean ready) {
        int m = Core.sleepMinutes(this), w = Core.windowMinutes(this);
        LinearLayout sec = section("When it turns gray");

        LinearLayout s1 = vertical();
        s1.addView(stepTitle("Your phone goes to sleep"));
        s1.addView(stepSub("Screen off, always-on display, or the charging screen saver."));
        sec.addView(timeline(1, s1, false));

        LinearLayout s2 = vertical();
        s2.addView(stepTitle("It stays asleep for " + minutes(m)));
        s2.addView(stepSub("Waking the phone starts the count again."));
        add(s2, choices(Core.SLEEP_CHOICES, m, "sleepMin", "Minutes asleep"), 12, 0);

        List<String> pkgs = new ArrayList<>();
        for (String pkg : Core.exceptApps(this)) if (Core.label(this, pkg) != null) pkgs.add(pkg);
        LinearLayout s3 = vertical();
        if (pkgs.isEmpty()) {
            sec.addView(timeline(2, s2, false));
            s3.addView(stepTitle("Then it turns gray, every time"));
            s3.addView(stepSub("Pick apps like Maps, and it stays in color if you used one just before the phone slept."));
            addWrap(s3, secondaryButton("Choose apps", v -> startActivity(new Intent(this, PickerActivity.class))), 12);
            sec.addView(timeline(3, s3, true));
        } else {
            sec.addView(timeline(2, s2, false));
            s3.addView(stepTitle("Unless you used one of these apps"));
            LinearLayout apps = vertical();
            for (String pkg : pkgs) apps.addView(appRow(pkg));
            add(s3, apps, 4, 0);
            addWrap(s3, secondaryButton("Edit apps", v -> startActivity(new Intent(this, PickerActivity.class))), 6);
            sec.addView(timeline(3, s3, false));

            LinearLayout s4 = vertical();
            s4.addView(stepTitle("In the " + minutes(w) + " before it slept"));
            s4.addView(stepSub("Use earlier than that doesn’t count."));
            add(s4, choices(Core.WINDOW_CHOICES, w, "windowMin", "Minutes before sleep"), 12, 0);
            sec.addView(timeline(4, s4, true));
        }

        add(sec, hairline(), 20, 0);
        LinearLayout more = horizontal();
        more.setMinimumHeight(dp(72));
        LinearLayout mw = vertical();
        mw.addView(text("Change what the mode does", 16, TEXT, false));
        mw.addView(text(Core.RULE_NAME + " in Settings › Modes", 14, MUTED, false));
        more.addView(mw, new LinearLayout.LayoutParams(0, -2, 1));
        more.addView(text("›", 24, MUTED, false));
        more.setBackground(ripple(null, overlay(TEXT)));
        more.setOnClickListener(v -> openModeSettings());
        setEnabled(more, ready);
        sec.addView(more);
        add(sec, hairline(), 0, 0);
    }

    /** A numbered step with a line down to the next one. */
    private View timeline(int n, View body, boolean last) {
        LinearLayout row = horizontal();
        row.setGravity(Gravity.TOP);
        row.setPadding(0, n == 1 ? dp(16) : dp(6), 0, 0);
        if (!last) body.setPadding(0, 0, 0, dp(18));
        LinearLayout rail = vertical();
        rail.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView num = text(String.valueOf(n), 13, TEXT, true);
        num.setGravity(Gravity.CENTER);
        num.setBackground(rounded(RAISED, R_ROUND, 0));
        num.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        rail.addView(num, new LinearLayout.LayoutParams(dp(26), dp(26)));
        if (!last) {
            View line = new View(this);
            line.setBackgroundColor(CARD_LINE);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(dp(2), 0, 1);
            llp.topMargin = dp(6); // runs down to the next number
            rail.addView(line, llp);
        }
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(dp(26), -1);
        rlp.rightMargin = dp(14);
        row.addView(rail, rlp);
        row.addView(body, new LinearLayout.LayoutParams(0, -2, 1));
        return row;
    }

    private TextView stepTitle(String s) {
        TextView t = text(s, 16, TEXT, true);
        t.setPadding(0, dp(2), 0, dp(2));
        return t;
    }

    private TextView stepSub(String s) { return text(s, 14, MUTED, false); }

    private View appRow(String pkg) {
        LinearLayout row = horizontal();
        row.setMinimumHeight(dp(44));
        ImageView icon = new ImageView(this);
        try { icon.setImageDrawable(getPackageManager().getApplicationIcon(pkg)); } catch (Exception ignored) {}
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(28), dp(28));
        ilp.rightMargin = dp(12);
        row.addView(icon, ilp);
        row.addView(text(Core.label(this, pkg), 15, TEXT, false));
        return row;
    }

    /** An M3 segmented row of minute values; picking one saves it under prefKey. */
    private View choices(int[] values, int current, String prefKey, String what) {
        String[] labels = new String[values.length];
        int sel = -1;
        for (int i = 0; i < values.length; i++) {
            labels[i] = values[i] + " min";
            if (values[i] == current) sel = i;
        }
        LinearLayout[] holder = new LinearLayout[1];
        LinearLayout row = segmented(labels, sel, i -> {
            holder[0].performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            Core.prefs(this).edit().putInt(prefKey, values[i]).apply();
            render();
        });
        holder[0] = row;
        for (int i = 0; i < values.length; i++)
            row.getChildAt(i).setContentDescription(what + ": " + values[i] + (i == sel ? ", selected" : ""));
        return row;
    }

    // ---- history -----------------------------------------------------------------------

    private void historyCard() {
        LinearLayout sec = section("Recent activity");
        List<Core.Event> events = Core.events(this, 10);
        if (events.isEmpty()) {
            TextView t = text("Nothing yet. Entries show up here after your phone has slept.", 15, MUTED, false);
            t.setPadding(0, dp(10), 0, 0);
            sec.addView(t);
            return;
        }
        LinearLayout key = horizontal();
        key.setPadding(0, dp(8), 0, 0);
        key.addView(keyItem(dotOn(), "Turned gray"));
        key.addView(keyItem(dotSkip(), "Stayed in color"));
        key.addView(keyItem(dotOther(), "Other"));
        sec.addView(key);

        String lastDay = null;
        for (Core.Event e : events) {
            String day = DateUtils.isToday(e.time) ? "Today"
                    : DateUtils.isToday(e.time + DateUtils.DAY_IN_MILLIS) ? "Yesterday"
                    : DateUtils.formatDateTime(this, e.time, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_ABBREV_MONTH
                            | DateUtils.FORMAT_SHOW_WEEKDAY | DateUtils.FORMAT_ABBREV_WEEKDAY);
            if (!day.equals(lastDay)) {
                TextView d = text(day, 14, ACCENT, true);
                d.setPadding(0, dp(20), 0, dp(2));
                sec.addView(d);
                lastDay = day;
            }
            LinearLayout row = horizontal();
            row.setGravity(Gravity.TOP);
            row.setPadding(0, dp(10), 0, 0);
            View dot = new View(this);
            dot.setBackground(e.kind.equals("on") ? dotOn() : e.kind.equals("skip") ? dotSkip() : dotOther());
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(10), dp(10));
            dlp.rightMargin = dp(14);
            dlp.topMargin = dp(6);
            row.addView(dot, dlp);
            row.addView(text(plain(e.text), 15, TEXT, false), new LinearLayout.LayoutParams(0, -2, 1));
            TextView when = text(Core.clock(this, e.time), 13, MUTED, false);
            when.setPadding(dp(12), dp(2), 0, 0);
            row.addView(when);
            sec.addView(row);
        }
    }

    /** The log says "on" and "off" for the mode; the screen speaks of gray and color. */
    private static String plain(String t) {
        return t.replace("Turned on from the app", "Turned gray from the app")
                .replace("Turned off from the app", "Color back on from the app")
                .replace("Turned on after", "Turned gray after")
                .replace("Left it off: you used", "Stayed in color: you used");
    }

    private Drawable dotOn() { return rounded(ACCENT, R_ROUND, 0); }
    private Drawable dotSkip() { GradientDrawable g = rounded(0, R_ROUND, 0); g.setStroke(dp(2), ACCENT); return g; }
    private Drawable dotOther() { return rounded(OUTLINE, R_ROUND, 0); }

    private View keyItem(Drawable d, String label) {
        LinearLayout item = horizontal();
        View dot = new View(this);
        dot.setBackground(d);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(10), dp(10));
        lp.rightMargin = dp(6);
        item.addView(dot, lp);
        item.addView(text(label, 13, MUTED, false));
        item.setPadding(0, 0, dp(16), 0);
        return item;
    }

    // ---- actions -------------------------------------------------------------------------

    private static String minutes(int m) { return m + (m == 1 ? " minute" : " minutes"); }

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
