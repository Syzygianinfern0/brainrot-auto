package dev.sharan.brainrot;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Pick the apps that keep the mode off when used shortly before the phone sleeps. */
public class PickerActivity extends Ui {
    static final class App { String pkg, label; Drawable icon; }

    private LinearLayout list;
    private TextView count;
    private final List<App> apps = new ArrayList<>();
    private final Map<String, View> rows = new HashMap<>();
    private Set<String> picked;
    private String query = "";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        picked = Core.exceptApps(this);
        LinearLayout page = scrollingPage(12);

        LinearLayout header = horizontal();
        header.setMinimumHeight(dp(56));
        TextView back = text("←", 22, TEXT, false);
        back.setGravity(Gravity.CENTER);
        back.setContentDescription("Back");
        back.setBackground(ripple(rounded(Color.TRANSPARENT, R_ROUND, 0), overlay(TEXT)));
        back.setOnClickListener(v -> finish());
        pressable(back);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(48), dp(48));
        blp.leftMargin = dp(-8);
        blp.rightMargin = dp(6);
        header.addView(back, blp);
        TextView title = text("Apps that keep it off", 22, TEXT, true);
        title.setAccessibilityHeading(true);
        header.addView(title);
        add(page, header, 0, 4);

        TextView sub = text("If you used one of these in the " + Core.windowMinutes(this)
                + " minutes before your phone slept, it stays in color.", 16, MUTED, false);
        add(page, sub, 0, 16);

        EditText search = new EditText(this);
        search.setHint("Search apps");
        search.setHintTextColor(FAINT);
        search.setTextColor(TEXT);
        search.setTextSize(16);
        search.setSingleLine(true);
        search.setMinHeight(dp(52));
        search.setPadding(dp(18), 0, dp(18), 0);
        search.setBackground(rounded(SUNK, R_PANEL, OUTLINE));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) {
                query = s.toString().trim().toLowerCase(Locale.ROOT);
                filter();
            }
        });
        add(page, search, 0, 12);

        count = text("", 13, MUTED, true);
        count.setPadding(dp(4), 0, 0, 0);
        add(page, count, 0, 8);
        updateCount();

        list = card();
        list.setPadding(dp(6), dp(6), dp(6), dp(6));
        TextView loading = text("Loading apps…", 15, MUTED, false);
        loading.setPadding(dp(12), dp(12), dp(12), dp(12));
        list.addView(loading);
        add(page, list, 0, 0);

        new Thread(this::loadApps).start();
    }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        Map<String, App> found = new HashMap<>();
        for (ResolveInfo r : pm.queryIntentActivities(launcher, 0)) {
            String pkg = r.activityInfo.packageName;
            if (pkg.equals(getPackageName()) || found.containsKey(pkg)) continue;
            App a = new App();
            a.pkg = pkg;
            a.label = r.activityInfo.applicationInfo.loadLabel(pm).toString();
            a.icon = r.activityInfo.applicationInfo.loadIcon(pm);
            found.put(pkg, a);
        }
        List<App> sorted = new ArrayList<>(found.values());
        // Picked apps first, then A to Z. The order stays put while you tick things.
        sorted.sort((x, y) -> {
            boolean px = picked.contains(x.pkg), py = picked.contains(y.pkg);
            if (px != py) return px ? -1 : 1;
            return x.label.compareToIgnoreCase(y.label);
        });
        runOnUiThread(() -> {
            apps.addAll(sorted);
            list.removeAllViews();
            for (App a : apps) {
                View row = row(a);
                rows.put(a.pkg, row);
                list.addView(row);
            }
            filter();
        });
    }

    private View row(App a) {
        LinearLayout row = horizontal();
        row.setMinimumHeight(dp(56));
        row.setPadding(dp(12), dp(6), dp(12), dp(6));
        row.setBackground(ripple(rounded(Color.TRANSPARENT, R_PANEL, 0), overlay(TEXT)));
        ImageView icon = new ImageView(this);
        icon.setImageDrawable(a.icon);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(36), dp(36));
        ilp.rightMargin = dp(14);
        row.addView(icon, ilp);
        row.addView(text(a.label, 16, TEXT, false), new LinearLayout.LayoutParams(0, -2, 1));
        TextView check = text("", 14, INK, true);
        check.setGravity(Gravity.CENTER);
        check.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(check, new LinearLayout.LayoutParams(dp(24), dp(24)));
        paint(check, picked.contains(a.pkg));
        row.setContentDescription(a.label);
        row.setStateDescription(picked.contains(a.pkg) ? "Picked" : "Not picked");
        row.setOnClickListener(v -> {
            boolean on = !picked.contains(a.pkg);
            if (on) picked.add(a.pkg); else picked.remove(a.pkg);
            Core.setExceptApps(this, picked);
            paint(check, on);
            row.setStateDescription(on ? "Picked" : "Not picked");
            v.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
            updateCount();
        });
        return row;
    }

    private void paint(TextView check, boolean on) {
        check.setText(on ? "✓" : "");
        check.setBackground(on ? rounded(ACCENT, R_ROUND, 0) : rounded(Color.TRANSPARENT, R_ROUND, OUTLINE));
    }

    private void updateCount() {
        int n = 0;
        for (String pkg : picked) if (Core.label(this, pkg) != null) n++; // skip uninstalled ones
        count.setText(n == 0 ? "None picked, so it always turns gray" : n == 1 ? "1 app picked" : n + " apps picked");
    }

    private void filter() {
        for (App a : apps) {
            View row = rows.get(a.pkg);
            if (row != null) row.setVisibility(query.isEmpty()
                    || a.label.toLowerCase(Locale.ROOT).contains(query) ? View.VISIBLE : View.GONE);
        }
    }
}
