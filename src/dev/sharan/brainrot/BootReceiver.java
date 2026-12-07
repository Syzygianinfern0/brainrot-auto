package dev.sharan.brainrot;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        Core.log(c, "start on " + i.getAction());
        Core.startService(c);
    }
}
