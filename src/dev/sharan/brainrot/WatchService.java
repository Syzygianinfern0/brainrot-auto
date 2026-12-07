package dev.sharan.brainrot;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.os.IBinder;

/** Keeps a screen on/off listener alive (these broadcasts can't be declared in the manifest). */
public class WatchService extends Service {
    private BroadcastReceiver receiver;

    @Override public void onCreate() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("watch", "Watcher", NotificationManager.IMPORTANCE_MIN));
        Notification n = new Notification.Builder(this, "watch")
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .setContentTitle("Brain Rot Auto is watching")
                .setOngoing(true).build();
        startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);

        receiver = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                switch (i.getAction()) {
                    case Intent.ACTION_SCREEN_OFF: Core.onSleep(c, false); break;
                    case Intent.ACTION_DREAMING_STARTED: Core.onSleep(c, true); break;
                    case Intent.ACTION_DREAMING_STOPPED:
                        // Either the user woke the phone, or the screen saver gave way to screen-off.
                        Core.prefs(c).edit().remove("dreaming").apply();
                        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                            if (getSystemService(android.os.PowerManager.class).isInteractive()) Core.onScreenOn(c);
                        }, 1500);
                        break;
                    default: Core.onScreenOn(c); // SCREEN_ON, USER_PRESENT
                }
            }
        };
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_USER_PRESENT);
        f.addAction(Intent.ACTION_DREAMING_STARTED);
        f.addAction(Intent.ACTION_DREAMING_STOPPED);
        registerReceiver(receiver, f, Context.RECEIVER_NOT_EXPORTED);
        Core.ensureRule(this);
        Core.log(this, "watcher started");
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) { return START_STICKY; }

    @Override public void onDestroy() {
        if (receiver != null) unregisterReceiver(receiver);
        Core.log(this, "watcher stopped");
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
