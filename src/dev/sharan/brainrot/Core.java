package dev.sharan.brainrot;

import android.app.AlarmManager;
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
import android.service.notification.Condition;
import android.service.notification.ZenDeviceEffects;
import android.util.Log;

import java.io.File;
import java.io.FileWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Map;

/** All the logic: timer, Maps check, and the mode itself. */
final class Core {
    static final String TAG = "BrainRot";
    static final long SLEEP_MS = 5 * 60_000L;       // screen off this long...
    static final long MAPS_WINDOW_MS = 15 * 60_000L; // ...and no Maps in the 15 min before screen-off
    static final String MAPS = "com.google.android.apps.maps";
    static final String RULE_NAME = "Brain Rot (auto)";
    static final Uri CONDITION_ID = Uri.parse("condition://dev.sharan.brainrot/screen-off");

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("state", Context.MODE_PRIVATE);
    }

    static void log(Context c, String msg) {
        Log.i(TAG, msg);
        try {
            File f = new File(c.getFilesDir(), "log.txt");
            if (f.length() > 200_000) f.delete();
            try (FileWriter w = new FileWriter(f, true)) {
                String ts = new SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(new Date());
                w.write(ts + "  " + msg + "\n");
            }
        } catch (Exception ignored) {}
    }

    static PendingIntent alarmIntent(Context c) {
        return PendingIntent.getBroadcast(c, 0, new Intent(c, AlarmReceiver.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** Screen off, or the charging screen saver started. Keeps the earlier start if already asleep. */
    static void onSleep(Context c, boolean dreaming) {
        if (dreaming) prefs(c).edit().putBoolean("dreaming", true).apply();
        if (prefs(c).getLong("offAt", 0) != 0) return;
        long now = System.currentTimeMillis();
        prefs(c).edit().putLong("offAt", now).apply();
        AlarmManager am = c.getSystemService(AlarmManager.class);
        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, now + SLEEP_MS, alarmIntent(c));
        log(c, (dreaming ? "screen saver" : "screen off") + ", check in 5 min");
    }

    static void onScreenOn(Context c) {
        c.getSystemService(AlarmManager.class).cancel(alarmIntent(c));
        prefs(c).edit().remove("offAt").remove("dreaming").apply();
    }

    static boolean asleep(Context c) {
        return !c.getSystemService(PowerManager.class).isInteractive() || prefs(c).getBoolean("dreaming", false);
    }

    /** Called by the alarm 5 minutes after the screen went off. */
    static void onTimer(Context c) {
        long offAt = prefs(c).getLong("offAt", 0);
        if (offAt == 0 || !asleep(c)) {
            log(c, "timer fired but screen is on; skipping");
            return;
        }
        long since = offAt - MAPS_WINDOW_MS;
        if (mapsUsedSince(c, since)) {
            log(c, "Maps used in the 15 min before screen-off; leaving mode alone");
            return;
        }
        activate(c);
    }

    static boolean mapsUsedSince(Context c, long since) {
        UsageStatsManager usm = c.getSystemService(UsageStatsManager.class);
        UsageEvents ev = usm.queryEvents(since, System.currentTimeMillis());
        UsageEvents.Event e = new UsageEvents.Event();
        while (ev.hasNextEvent()) {
            ev.getNextEvent(e);
            // Only real on-screen use counts; system events (standby bucket, etc.) don't.
            int t = e.getEventType();
            if (MAPS.equals(e.getPackageName())
                    && (t == UsageEvents.Event.ACTIVITY_RESUMED || t == UsageEvents.Event.ACTIVITY_PAUSED)) return true;
        }
        // Maps could have stayed in front since before the window (no events inside it).
        Map<String, android.app.usage.UsageStats> agg = usm.queryAndAggregateUsageStats(since, System.currentTimeMillis());
        android.app.usage.UsageStats s = agg.get(MAPS);
        return s != null && s.getLastTimeVisible() >= since;
    }

    /** Returns the id of our mode, creating it the first time. */
    static String ensureRule(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (!nm.isNotificationPolicyAccessGranted()) {
            log(c, "no Do Not Disturb access; run setup again");
            return null;
        }
        String id = prefs(c).getString("ruleId", null);
        if (id != null && nm.getAutomaticZenRule(id) != null) return id;
        for (Map.Entry<String, AutomaticZenRule> e : nm.getAutomaticZenRules().entrySet()) {
            if (CONDITION_ID.equals(e.getValue().getConditionId())) {
                prefs(c).edit().putString("ruleId", e.getKey()).apply();
                return e.getKey();
            }
        }
        // Same as the user's Brain Rot mode: nothing silenced, grayscale + dim wallpaper.
        AutomaticZenRule rule = new AutomaticZenRule.Builder(RULE_NAME, CONDITION_ID)
                .setType(AutomaticZenRule.TYPE_OTHER)
                .setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
                .setDeviceEffects(new ZenDeviceEffects.Builder()
                        .setShouldDisplayGrayscale(true)
                        .setShouldDimWallpaper(true)
                        .build())
                .setConfigurationActivity(new ComponentName(c, MainActivity.class))
                .setManualInvocationAllowed(true)
                .setTriggerDescription("Screen off 5 min, no Maps in the 15 min before")
                .build();
        id = nm.addAutomaticZenRule(rule);
        prefs(c).edit().putString("ruleId", id).apply();
        log(c, "created mode '" + RULE_NAME + "' (" + id + ")");
        return id;
    }

    static void activate(Context c) {
        String id = ensureRule(c);
        if (id == null) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm.getAutomaticZenRuleState(id) == Condition.STATE_TRUE) {
            log(c, "mode already on");
            return;
        }
        // FALSE first clears any "user turned it off" snooze so TRUE takes effect.
        nm.setAutomaticZenRuleState(id, new Condition(CONDITION_ID, "", Condition.STATE_FALSE, Condition.SOURCE_CONTEXT));
        nm.setAutomaticZenRuleState(id, new Condition(CONDITION_ID, "Screen was off 5 min",
                Condition.STATE_TRUE, Condition.SOURCE_CONTEXT));
        log(c, "mode switched ON");
    }

    static void startService(Context c) {
        c.startForegroundService(new Intent(c, WatchService.class));
    }

    static String readLog(Context c) {
        try {
            byte[] b = java.nio.file.Files.readAllBytes(new File(c.getFilesDir(), "log.txt").toPath());
            String s = new String(b);
            return s.length() > 4000 ? s.substring(s.length() - 4000) : s;
        } catch (Exception e) { return "(no log yet)"; }
    }
}
