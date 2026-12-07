package dev.sharan.brainrot;

import android.app.AlarmManager;
import android.app.AppOpsManager;
import android.app.AutomaticZenRule;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.PowerManager;
import android.os.Process;
import android.service.notification.Condition;
import android.service.notification.ZenDeviceEffects;
import android.text.format.DateFormat;
import android.util.Log;

import java.io.File;
import java.io.FileWriter;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;

/** All the logic: timer, Maps check, the mode itself, and a small history. */
final class Core {
    static final String TAG = "BrainRot";
    static final long SLEEP_MS = 5 * 60_000L;       // asleep this long...
    static final long MAPS_WINDOW_MS = 15 * 60_000L; // ...and no Maps in the 15 min before falling asleep
    static final String MAPS = "com.google.android.apps.maps";
    static final String RULE_NAME = "Brain Rot (auto)";
    static final Uri CONDITION_ID = Uri.parse("condition://dev.sharan.brainrot/screen-off");

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("state", Context.MODE_PRIVATE);
    }

    // ---- history -------------------------------------------------------------------------

    /** kind: on, off, skip, info */
    static void log(Context c, String kind, String msg) {
        Log.i(TAG, kind + ": " + msg);
        try {
            File f = new File(c.getFilesDir(), "events.txt");
            if (f.length() > 100_000) f.delete();
            try (FileWriter w = new FileWriter(f, true)) {
                w.write(System.currentTimeMillis() + "|" + kind + "|" + msg.replace('\n', ' ') + "\n");
            }
        } catch (Exception ignored) {}
    }

    static final class Event { long time; String kind; String text; }

    static List<Event> events(Context c, int max) {
        List<Event> out = new ArrayList<>();
        try {
            List<String> lines = Files.readAllLines(new File(c.getFilesDir(), "events.txt").toPath());
            for (int i = lines.size() - 1; i >= 0 && out.size() < max; i--) {
                String[] p = lines.get(i).split("\\|", 3);
                if (p.length < 3) continue;
                Event e = new Event();
                e.time = Long.parseLong(p[0]); e.kind = p[1]; e.text = p[2];
                out.add(e);
            }
        } catch (Exception ignored) {}
        return out;
    }

    static String clock(Context c, long t) {
        return DateFormat.getTimeFormat(c).format(new Date(t));
    }

    // ---- sleep timer ---------------------------------------------------------------------

    static PendingIntent alarmIntent(Context c) {
        return PendingIntent.getBroadcast(c, 0, new Intent(c, AlarmReceiver.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** Screen off, or the charging screen saver / always-on display started. Keeps the earlier start. */
    static void onSleep(Context c, boolean dreaming) {
        if (dreaming) prefs(c).edit().putBoolean("dreaming", true).apply();
        if (prefs(c).getLong("offAt", 0) != 0) return;
        long now = System.currentTimeMillis();
        prefs(c).edit().putLong("offAt", now).apply();
        c.getSystemService(AlarmManager.class)
                .setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, now + SLEEP_MS, alarmIntent(c));
        Log.i(TAG, "asleep; checking in 5 min");
    }

    static void onScreenOn(Context c) {
        c.getSystemService(AlarmManager.class).cancel(alarmIntent(c));
        prefs(c).edit().remove("offAt").remove("dreaming").apply();
    }

    static boolean asleep(Context c) {
        return !c.getSystemService(PowerManager.class).isInteractive() || prefs(c).getBoolean("dreaming", false);
    }

    /** Called by the alarm 5 minutes after the phone went to sleep. */
    static void onTimer(Context c) {
        long offAt = prefs(c).getLong("offAt", 0);
        if (offAt == 0 || !asleep(c)) return;
        long maps = lastMapsUse(c, offAt - MAPS_WINDOW_MS);
        if (maps > 0) {
            log(c, "skip", "Left it off: you used Maps at " + clock(c, maps));
            return;
        }
        if (isOn(c)) return;
        if (activate(c)) log(c, "on", "Turned on after 5 minutes asleep");
    }

    /** Time Maps was last on screen since {@code since}, or 0. */
    static long lastMapsUse(Context c, long since) {
        if (!hasUsageAccess(c)) return 0;
        UsageStatsManager usm = c.getSystemService(UsageStatsManager.class);
        long now = System.currentTimeMillis(), last = 0;
        UsageEvents ev = usm.queryEvents(since, now);
        UsageEvents.Event e = new UsageEvents.Event();
        while (ev.hasNextEvent()) {
            ev.getNextEvent(e);
            // Only real on-screen use counts; system events (standby bucket, etc.) don't.
            int t = e.getEventType();
            if (MAPS.equals(e.getPackageName())
                    && (t == UsageEvents.Event.ACTIVITY_RESUMED || t == UsageEvents.Event.ACTIVITY_PAUSED)) {
                last = Math.max(last, e.getTimeStamp());
            }
        }
        if (last > 0) return last;
        // Maps could have stayed in front since before the window (no events inside it).
        android.app.usage.UsageStats s = usm.queryAndAggregateUsageStats(since, now).get(MAPS);
        return s != null && s.getLastTimeVisible() >= since ? s.getLastTimeVisible() : 0;
    }

    // ---- permissions ---------------------------------------------------------------------

    static boolean hasModesAccess(Context c) {
        return c.getSystemService(NotificationManager.class).isNotificationPolicyAccessGranted();
    }

    static boolean hasUsageAccess(Context c) {
        return c.getSystemService(AppOpsManager.class).unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName())
                == AppOpsManager.MODE_ALLOWED;
    }

    static boolean hasBatteryExemption(Context c) {
        return c.getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(c.getPackageName());
    }

    // ---- the mode ------------------------------------------------------------------------

    /** Returns the id of our mode, creating it the first time; null without Modes access. */
    static String ensureRule(Context c) {
        if (!hasModesAccess(c)) return null;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        String id = prefs(c).getString("ruleId", null);
        if (id == null || nm.getAutomaticZenRule(id) == null) {
            id = null;
            for (Map.Entry<String, AutomaticZenRule> e : nm.getAutomaticZenRules().entrySet()) {
                if (CONDITION_ID.equals(e.getValue().getConditionId())) id = e.getKey();
            }
        }
        if (id == null) {
            // Same as the original manual Brain Rot mode: nothing silenced, grayscale + dim wallpaper.
            AutomaticZenRule rule = new AutomaticZenRule.Builder(RULE_NAME, CONDITION_ID)
                    .setType(AutomaticZenRule.TYPE_OTHER)
                    .setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
                    .setDeviceEffects(new ZenDeviceEffects.Builder()
                            .setShouldDisplayGrayscale(true)
                            .setShouldDimWallpaper(true)
                            .build())
                    .setIconResId(R.drawable.ic_stat)
                    .setConfigurationActivity(new ComponentName(c, MainActivity.class))
                    .setManualInvocationAllowed(true)
                    .setTriggerDescription("After 5 min asleep, unless you used Maps")
                    .build();
            id = nm.addAutomaticZenRule(rule);
            log(c, "info", "Created the mode “" + RULE_NAME + "”");
        } else if (!prefs(c).getBoolean("iconV2", false)) {
            // Upgrade from 1.0: give the existing mode the new icon and wording.
            AutomaticZenRule r = new AutomaticZenRule.Builder(nm.getAutomaticZenRule(id))
                    .setIconResId(R.drawable.ic_stat)
                    .setTriggerDescription("After 5 min asleep, unless you used Maps")
                    .build();
            nm.updateAutomaticZenRule(id, r);
        }
        prefs(c).edit().putString("ruleId", id).putBoolean("iconV2", true).apply();
        return id;
    }

    static boolean isOn(Context c) {
        String id = ensureRule(c);
        return id != null && c.getSystemService(NotificationManager.class)
                .getAutomaticZenRuleState(id) == Condition.STATE_TRUE;
    }

    static boolean activate(Context c) {
        String id = ensureRule(c);
        if (id == null) return false;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        // FALSE first clears any "user turned it off" snooze so TRUE takes effect.
        nm.setAutomaticZenRuleState(id, new Condition(CONDITION_ID, "", Condition.STATE_FALSE, Condition.SOURCE_CONTEXT));
        nm.setAutomaticZenRuleState(id, new Condition(CONDITION_ID, "Phone was asleep 5 min",
                Condition.STATE_TRUE, Condition.SOURCE_CONTEXT));
        return true;
    }

    static void deactivate(Context c) {
        String id = ensureRule(c);
        if (id == null) return;
        c.getSystemService(NotificationManager.class).setAutomaticZenRuleState(id,
                new Condition(CONDITION_ID, "", Condition.STATE_FALSE, Condition.SOURCE_USER_ACTION));
    }

    static void startService(Context c) {
        c.startForegroundService(new Intent(c, WatchService.class));
    }

}
