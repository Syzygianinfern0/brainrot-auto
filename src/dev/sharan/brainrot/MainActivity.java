package dev.sharan.brainrot;

import android.app.Activity;
import android.app.NotificationManager;
import android.app.AppOpsManager;
import android.os.Bundle;
import android.os.Process;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Status screen. Also the mode's settings link in Settings > Modes. */
public class MainActivity extends Activity {
    private TextView text;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(48, 160, 48, 48);
        Button test = new Button(this);
        test.setText("Turn mode on now (test)");
        test.setOnClickListener(v -> { Core.activate(this); refresh(); });
        l.addView(test);
        text = new TextView(this);
        text.setTextIsSelectable(true);
        ScrollView sv = new ScrollView(this);
        sv.addView(text);
        l.addView(sv);
        setContentView(l);
        Core.startService(this);
    }

    @Override protected void onResume() { super.onResume(); refresh(); }

    private void refresh() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        AppOpsManager ao = getSystemService(AppOpsManager.class);
        boolean usage = ao.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(), getPackageName()) == AppOpsManager.MODE_ALLOWED;
        text.setText("Rule: screen off 5 min and no Google Maps in the 15 min before → turn on '"
                + Core.RULE_NAME + "'. You turn it off yourself.\n\n"
                + "Do Not Disturb access: " + (nm.isNotificationPolicyAccessGranted() ? "yes" : "NO") + "\n"
                + "Usage access: " + (usage ? "yes" : "NO") + "\n\n"
                + Core.readLog(this));
    }
}
