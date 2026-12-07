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
    static final String MAPS = "com.google.android.apps.maps";
    static final int[] SLEEP_CHOICES = {1, 2, 5, 10, 15, 30};   // minutes asleep before turning on
    static final int[] WINDOW_CHOICES = {5, 10, 15, 30, 60};    // minutes before sleep that count as "recent"
    static final String RULE_NAME = "Brain Rot (auto)";
    static final Uri CONDITION_ID = Uri.parse("condition://dev.sharan.brainrot/screen-off");

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("state", Context.MODE_PRIVATE);
    }

    // ---- settings ------------------------------------------------------------------------

    static int sleepMinutes(Context c) { return prefs(c).getInt("sleepMin", 5); }
    static int windowMinutes(Context c) { return prefs(c).getInt("windowMin", 15); }
    static boolean paused(Context c) { return prefs(c).getBoolean("paused", false); }

    static final String TRANSIT = "com.thetransitapp.droid";
    static final java.util.Set<String> DEFAULT_APPS = java.util.Set.of(MAPS, TRANSIT);

    /** Apps that keep the mode off if used recently. Defaults to Google Maps and Transit. */
    static java.util.Set<String> exceptApps(Context c) {
        java.util.Set<String> saved = prefs(c).getStringSet("exceptApps", null);
        if (saved == null) return new java.util.TreeSet<>(DEFAULT_APPS);
        java.util.Set<String> apps = new java.util.TreeSet<>(saved);
        // 1.2 saved Maps alone as the default; add Transit once for those installs.
        if (!prefs(c).getBoolean("transitAdded", false)) {
            if (apps.equals(java.util.Set.of(MAPS))) apps.add(TRANSIT);
            setExceptApps(c, apps);
            prefs(c).edit().putBoolean("transitAdded", true).apply();
        }
        return apps;
    }

    static void setExceptApps(Context c, java.util.Set<String> apps) {
        prefs(c).edit().putStringSet("exceptApps", new java.util.HashSet<>(apps)).apply();
    }

    static void setPaused(Context c, boolean p) {
        prefs(c).edit().putBoolean("paused", p).apply();
        if (p) onScreenOn(c); // drop any pending timer
        log(c, "info", p ? "Paused" : "Resumed");
    }

    static String label(Context c, String pkg) {
        try {
            android.content.pm.PackageManager pm = c.getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) { return null; } // not installed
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
        if (paused(c)) return;
        if (prefs(c).getLong("offAt", 0) != 0) return;
        long now = System.currentTimeMillis();
        prefs(c).edit().putLong("offAt", now).apply();
        c.getSystemService(AlarmManager.class)
                .setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, now + sleepMinutes(c) * 60_000L, alarmIntent(c));
        Log.i(TAG, "asleep; checking in " + sleepMinutes(c) + " min");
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
        if (offAt == 0 || !asleep(c) || paused(c)) return;
        String[] used = new String[1];
        long when = lastExceptUse(c, offAt - windowMinutes(c) * 60_000L, used);
        if (when > 0) {
            String name = label(c, used[0]);
            log(c, "skip", "Left it off: you used " + (name != null ? name : used[0]) + " at " + clock(c, when));
            return;
        }
        if (isOn(c)) return;
        int m = sleepMinutes(c);
        if (activate(c)) log(c, "on", "Turned on after " + m + (m == 1 ? " minute" : " minutes") + " asleep");
    }

    /** Last time one of the exception apps was on screen since {@code since}, or 0; its package in which[0]. */
    static long lastExceptUse(Context c, long since, String[] which) {
        java.util.Set<String> apps = exceptApps(c);
        if (apps.isEmpty() || !hasUsageAccess(c)) return 0;
        UsageStatsManager usm = c.getSystemService(UsageStatsManager.class);
        long now = System.currentTimeMillis(), last = 0;
        UsageEvents ev = usm.queryEvents(since, now);
        UsageEvents.Event e = new UsageEvents.Event();
        while (ev.hasNextEvent()) {
            ev.getNextEvent(e);
            // Only real on-screen use counts; system events (standby bucket, etc.) don't.
            int t = e.getEventType();
            if (apps.contains(e.getPackageName()) && e.getTimeStamp() > last
                    && (t == UsageEvents.Event.ACTIVITY_RESUMED || t == UsageEvents.Event.ACTIVITY_PAUSED)) {
                last = e.getTimeStamp();
                which[0] = e.getPackageName();
            }
        }
        if (last > 0) return last;
        // An app could have stayed in front since before the window (no events inside it).
        Map<String, android.app.usage.UsageStats> agg = usm.queryAndAggregateUsageStats(since, now);
        for (String p : apps) {
            android.app.usage.UsageStats s = agg.get(p);
            if (s != null && s.getLastTimeVisible() >= since && s.getLastTimeVisible() > last) {
                last = s.getLastTimeVisible();
                which[0] = p;
            }
        }
        return last;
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
                    .setTriggerDescription("After your phone has been asleep a while")
                    .build();
            id = nm.addAutomaticZenRule(rule);
            log(c, "info", "Created the mode “" + RULE_NAME + "”");
        } else if (!prefs(c).getBoolean("iconV3", false)) {
            // Upgrade from 1.0: give the existing mode the new icon and wording.
            AutomaticZenRule r = new AutomaticZenRule.Builder(nm.getAutomaticZenRule(id))
                    .setIconResId(R.drawable.ic_stat)
                    .setTriggerDescription("After your phone has been asleep a while")
                    .build();
            nm.updateAutomaticZenRule(id, r);
        }
        prefs(c).edit().putString("ruleId", id).putBoolean("iconV3", true).apply();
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
