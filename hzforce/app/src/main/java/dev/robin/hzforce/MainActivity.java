package dev.robin.hzforce;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;
import java.util.*;

/** Pick an app, force the phone's refresh rate settings to 120 Hz, open the app. */
public class MainActivity extends Activity {
    private static final String[] KEYS = {"min_refresh_rate", "peak_refresh_rate", "user_refresh_rate"};
    private String pkg;
    private String lastResult = "";
    private TextView status, info;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 64, 32, 32);
        TextView t = new TextView(this);
        t.setText("120 Hz Force"); t.setTextSize(26); t.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(t);
        info = new TextView(this);
        root.addView(info);
        status = new TextView(this);
        status.setText("Selected: none");
        root.addView(status);
        Button go = new Button(this);
        go.setText("Force 120 Hz + open selected app");
        go.setOnClickListener(v -> {
            if (pkg == null) { toast("Select an app first"); return; }
            if (!set(120)) return;
            Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
            if (i != null) startActivity(i);
        });
        root.addView(go);
        Button now = new Button(this);
        now.setText("Set 120 Hz now (phone default)");
        now.setOnClickListener(v -> set(120));
        root.addView(now);
        Button back = new Button(this);
        back.setText("Restore previous settings");
        back.setOnClickListener(v -> restore());
        root.addView(back);
        ListView list = new ListView(this);
        root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1f));

        PackageManager pm = getPackageManager();
        List<ResolveInfo> ri = pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        final List<String[]> apps = new ArrayList<>();
        for (ResolveInfo r : ri) if (!r.activityInfo.packageName.equals(getPackageName()))
            apps.add(new String[]{String.valueOf(r.loadLabel(pm)), r.activityInfo.packageName});
        Collections.sort(apps, (a, c) -> {
            boolean ar = a[1].contains("robin") || a[0].toLowerCase().contains("rix"), cr = c[1].contains("robin") || c[0].toLowerCase().contains("rix");
            if (ar != cr) return ar ? -1 : 1;
            return a[0].compareToIgnoreCase(c[0]);
        });
        List<String> names = new ArrayList<>();
        for (String[] a : apps) names.add(a[0] + "\n" + a[1]);
        list.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, names));
        list.setOnItemClickListener((p, v, i, id) -> { pkg = apps.get(i)[1]; status.setText("Selected: " + apps.get(i)[0]); });
        setContentView(root);
    }

    @Override protected void onResume() { super.onResume(); refreshInfo(); }

    private void refreshInfo() {
        ContentResolver cr = getContentResolver();
        info.setText((Settings.System.canWrite(this) ? "Permission: OK" : "Permission: missing (tap a button to grant 'Modify system settings')")
            + "\nNow: min " + Settings.System.getFloat(cr, KEYS[0], -1f) + ", peak " + Settings.System.getFloat(cr, KEYS[1], -1f)
            + ", user " + Settings.System.getInt(cr, KEYS[2], -1) + lastResult);
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    private boolean set(int hz) {
        if (!Settings.System.canWrite(this)) {
            toast("Allow 'Modify system settings' for 120 Hz Force, then press the button again");
            try { startActivity(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + getPackageName()))); } catch (Throwable ignored) {}
            return false;
        }
        SharedPreferences sp = getSharedPreferences("hz", MODE_PRIVATE);
        ContentResolver cr = getContentResolver();
        StringBuilder rs = new StringBuilder("\nResult: ");
        for (String k : KEYS) {
            try {
                if (!sp.contains("old_" + k)) sp.edit().putFloat("old_" + k, Settings.System.getFloat(cr, k, -1f)).apply();
                if (k.equals("user_refresh_rate")) Settings.System.putInt(cr, k, hz); else Settings.System.putFloat(cr, k, hz);
                rs.append(k).append(" OK; ");
            } catch (Throwable e) { rs.append(k).append(" BLOCKED by Android; "); }
        }
        lastResult = rs.toString();
        refreshInfo();
        return true;
    }

    private void restore() {
        if (!Settings.System.canWrite(this)) { set(120); return; }
        SharedPreferences sp = getSharedPreferences("hz", MODE_PRIVATE);
        ContentResolver cr = getContentResolver();
        for (String k : KEYS) {
            try {
                float o = sp.getFloat("old_" + k, -1f);
                if (o < 0) Settings.System.putString(cr, k, null);
                else if (k.equals("user_refresh_rate")) Settings.System.putInt(cr, k, (int) o);
                else Settings.System.putFloat(cr, k, o);
                sp.edit().remove("old_" + k).apply();
            } catch (Throwable ignored) {}
        }
        refreshInfo();
        toast("Restored");
    }
}
