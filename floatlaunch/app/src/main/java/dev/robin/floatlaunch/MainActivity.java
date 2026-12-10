package dev.robin.floatlaunch;

import android.app.Activity;
import android.app.ActivityOptions;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.*;

/** Opens an app in a "floating window" (freeform) that is sized to the full screen. */
public class MainActivity extends Activity {
    private String selectedPkg;
    private TextView status;
    private int method = 0;
    private final String[] METHODS = {
        "1: Freeform window, full-screen size (standard)",
        "2: Xiaomi floating window flag + full-screen size",
        "3: Only full-screen launch bounds",
        "4: Xiaomi freeform options (MiuiMultiWindowUtils) + bounds"
    };
    private CheckBox force120;
    private static final String[] HZ_KEYS = {"min_refresh_rate", "peak_refresh_rate", "user_refresh_rate"};
    private boolean canWrite() { return android.provider.Settings.System.canWrite(this); }
    private void askWrite() {
        try { startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_WRITE_SETTINGS, android.net.Uri.parse("package:" + getPackageName()))); } catch (Throwable ignored) {}
    }
    /** Writes the refresh-rate system settings (what Xiaomi's Adaptive/Custom setting stores). */
    private boolean setHz(int hz) {
        if (!canWrite()) { Toast.makeText(this, "Allow 'Modify system settings' for Float Launch, then try again", Toast.LENGTH_LONG).show(); askWrite(); return false; }
        android.content.SharedPreferences sp = getSharedPreferences("fl", MODE_PRIVATE);
        android.content.ContentResolver cr = getContentResolver();
        StringBuilder res = new StringBuilder();
        for (String k : HZ_KEYS) {
            try {
                if (!sp.contains("old_" + k)) sp.edit().putFloat("old_" + k, android.provider.Settings.System.getFloat(cr, k, -1f)).apply();
                if (k.equals("user_refresh_rate")) android.provider.Settings.System.putInt(cr, k, hz);
                else android.provider.Settings.System.putFloat(cr, k, hz);
                res.append(k).append("=").append(hz).append(" ");
            } catch (Throwable e) { res.append(k).append(" failed; "); }
        }
        Toast.makeText(this, res.toString(), Toast.LENGTH_LONG).show();
        return true;
    }
    private void restoreHz() {
        if (!canWrite()) { askWrite(); return; }
        android.content.SharedPreferences sp = getSharedPreferences("fl", MODE_PRIVATE);
        android.content.ContentResolver cr = getContentResolver();
        for (String k : HZ_KEYS) {
            try {
                float o = sp.getFloat("old_" + k, -1f);
                if (o < 0) android.provider.Settings.System.putString(cr, k, null);
                else if (k.equals("user_refresh_rate")) android.provider.Settings.System.putInt(cr, k, (int) o);
                else android.provider.Settings.System.putFloat(cr, k, o);
                sp.edit().remove("old_" + k).apply();
            } catch (Throwable ignored) {}
        }
        Toast.makeText(this, "Refresh rate settings restored", Toast.LENGTH_SHORT).show();
    }
    private int sizePct = 100;
    private final int[] ov = new int[4];
    private final SeekBar[] bars = new SeekBar[5];
    private static final int[] PRESET = {90, 70, 130, 40}; // top, bottom, left, right (px) - starting values, tune by hand
    private void addSlider(LinearLayout root, final String label, final int idx, int max, int init) {
        final TextView tv = new TextView(this);
        tv.setText(label + ": " + init + " px");
        root.addView(tv);
        SeekBar sb = new SeekBar(this);
        sb.setMax(max); sb.setProgress(init);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b2, int p, boolean u) { ov[idx] = p; tv.setText(label + ": " + p + " px"); }
            public void onStartTrackingTouch(SeekBar b2) {}
            public void onStopTrackingTouch(SeekBar b2) {}
        });
        bars[idx] = sb;
        root.addView(sb);
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 64, 32, 32);
        TextView t = new TextView(this);
        t.setText("Float Launch");
        t.setTextSize(26); t.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(t);
        TextView sub = new TextView(this);
        sub.setText("Pick an app, pick a method, tap Open. The app opens as a floating window that covers the whole screen, so the phone treats it as a window app (not a game).");
        root.addView(sub);
        Spinner sp = new Spinner(this);
        sp.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, METHODS));
        sp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> p, View v, int i, long id) { method = i; }
            public void onNothingSelected(AdapterView<?> p) {}
        });
        root.addView(sp);
        final TextView sz = new TextView(this);
        sz.setText("Window size: 100% of screen");
        root.addView(sz);
        SeekBar bar = new SeekBar(this);
        bar.setMax(60); bar.setProgress(60); bars[4] = bar; // 40..100 %
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b2, int p, boolean u) { sizePct = 40 + p; sz.setText("Window size: " + sizePct + "% of screen"); }
            public void onStartTrackingTouch(SeekBar b2) {}
            public void onStopTrackingTouch(SeekBar b2) {}
        });
        root.addView(bar);
        addSlider(root, "Extra at top (hides the 3-dot bar)", 0, 300, 0);
        addSlider(root, "Extra at bottom (hides the gesture line)", 1, 300, 0);
        addSlider(root, "Extra at left", 2, 300, 0);
        addSlider(root, "Extra at right", 3, 300, 0);
        Button preset = new Button(this);
        preset.setText("Auto-fit preset: Redmi 15 5G (landscape)");
        preset.setOnClickListener(v -> { sizePct = 100; for (int k = 0; k < 4; k++) { ov[k] = PRESET[k]; bars[k].setProgress(PRESET[k]); } bars[4].setProgress(60);
            Toast.makeText(this, "Preset set - tap Open", Toast.LENGTH_SHORT).show(); });
        root.addView(preset);
        force120 = new CheckBox(this);
        force120.setText("Force 120 Hz before opening the app");
        force120.setChecked(true);
        root.addView(force120);
        Button hzNow = new Button(this);
        hzNow.setText("Set 120 Hz as phone default now");
        hzNow.setOnClickListener(v -> setHz(120));
        root.addView(hzNow);
        Button hzBack = new Button(this);
        hzBack.setText("Restore previous refresh rate settings");
        hzBack.setOnClickListener(v -> restoreHz());
        root.addView(hzBack);
        Button go = new Button(this);
        go.setText("Open selected app");
        go.setOnClickListener(v -> open());
        root.addView(go);
        status = new TextView(this);
        status.setText("Selected: none");
        root.addView(status);
        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        root.addView(list, new LinearLayout.LayoutParams(-1, -2));

        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> ri = pm.queryIntentActivities(main, 0);
        final List<String[]> apps = new ArrayList<>();
        for (ResolveInfo r : ri) {
            String pkg = r.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue;
            apps.add(new String[]{String.valueOf(r.loadLabel(pm)), pkg});
        }
        // RixLauncher first
        Collections.sort(apps, (a, c) -> {
            boolean ar = a[0].toLowerCase().contains("rix"), cr = c[0].toLowerCase().contains("rix");
            if (ar != cr) return ar ? -1 : 1;
            return a[0].compareToIgnoreCase(c[0]);
        });
        List<String> names = new ArrayList<>();
        for (String[] a : apps) names.add(a[0] + "\n" + a[1]);
        for (int k = 0; k < apps.size(); k++) {
            final int idx = k;
            TextView row = new TextView(this);
            row.setText(names.get(k));
            row.setTextSize(16);
            row.setPadding(16, 24, 16, 24);
            row.setOnClickListener(v -> { selectedPkg = apps.get(idx)[1]; status.setText("Selected: " + apps.get(idx)[0]); });
            list.addView(row);
        }
        if (!apps.isEmpty() && apps.get(0)[0].toLowerCase().contains("rix")) {
            selectedPkg = apps.get(0)[1];
            status.setText("Selected: " + apps.get(0)[0]);
        }
        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);
    }

    private void open() {
        if (selectedPkg == null) { Toast.makeText(this, "Select an app first", Toast.LENGTH_SHORT).show(); return; }
        if (force120 != null && force120.isChecked() && canWrite()) setHz(120);
        else if (force120 != null && force120.isChecked()) { askWrite(); return; }
        Intent i = getPackageManager().getLaunchIntentForPackage(selectedPkg);
        if (i == null) { Toast.makeText(this, "Cannot open this app", Toast.LENGTH_SHORT).show(); return; }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_MULTIPLE_TASK);
        DisplayMetrics dm = new DisplayMetrics();
        getWindowManager().getDefaultDisplay().getRealMetrics(dm);
        int sw = Math.max(dm.widthPixels, dm.heightPixels), sh = Math.min(dm.widthPixels, dm.heightPixels); // games run landscape
        int w = sw * sizePct / 100, h = sh * sizePct / 100;
        int l = (sw - w) / 2, tp = (sh - h) / 2;
        Rect full = new Rect(l - ov[2], tp - ov[0], l + w + ov[3], tp + h + ov[1]);
        try {
            ActivityOptions o = null;
            if (method == 3) {
                try { // Xiaomi's own freeform helper (best effort)
                    Class<?> c = Class.forName("android.util.MiuiMultiWindowUtils");
                    o = (ActivityOptions) c.getMethod("getActivityOptions", android.content.Context.class, String.class, boolean.class, boolean.class)
                            .invoke(null, this, selectedPkg, true, false);
                } catch (Throwable ignored) {}
            }
            if (o == null) o = ActivityOptions.makeBasic();
            o.setLaunchBounds(full);
            Bundle bundle = o.toBundle();
            if (method == 0 || method == 1 || method == 3) {
                bundle.putInt("android.activity.windowingMode", 5); // WINDOWING_MODE_FREEFORM
            }
            if (method == 1) {
                try { // Xiaomi MIUI/HyperOS floating-window flag (best effort)
                    Intent.class.getMethod("addMiuiFlags", int.class).invoke(i, 0x2);
                } catch (Throwable ignored) {}
                i.putExtra("android.intent.extra.FREEFORM", true);
            }
            startActivity(i, bundle);
            // the app then turns landscape: ask once more with the same bounds so the window is resized to the rotated screen
            final Intent again = new Intent(i); again.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            final Bundle b2 = bundle;
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                try { startActivity(again, b2); } catch (Throwable ignored) {}
            }, 2500);
        } catch (Throwable e) {
            Toast.makeText(this, "Failed: " + e, Toast.LENGTH_LONG).show();
        }
    }
}
