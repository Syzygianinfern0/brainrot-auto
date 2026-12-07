package dev.sharan.brainrot;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AlarmReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        try { Core.onTimer(c); } catch (Exception e) { android.util.Log.e(Core.TAG, "timer", e); }
    }
}
