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
        "3: Only full-screen launch bounds"
    };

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
        Button go = new Button(this);
        go.setText("Open selected app");
        go.setOnClickListener(v -> open());
        root.addView(go);
        status = new TextView(this);
        status.setText("Selected: none");
        root.addView(status);
        ListView list = new ListView(this);
        root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1f));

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
        list.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, names));
        list.setOnItemClickListener((p, v, i, id) -> {
            selectedPkg = apps.get(i)[1];
            status.setText("Selected: " + apps.get(i)[0]);
        });
        if (!apps.isEmpty() && apps.get(0)[0].toLowerCase().contains("rix")) {
            selectedPkg = apps.get(0)[1];
            status.setText("Selected: " + apps.get(0)[0]);
        }
        setContentView(root);
    }

    private void open() {
        if (selectedPkg == null) { Toast.makeText(this, "Select an app first", Toast.LENGTH_SHORT).show(); return; }
        Intent i = getPackageManager().getLaunchIntentForPackage(selectedPkg);
        if (i == null) { Toast.makeText(this, "Cannot open this app", Toast.LENGTH_SHORT).show(); return; }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_MULTIPLE_TASK);
        DisplayMetrics dm = new DisplayMetrics();
        getWindowManager().getDefaultDisplay().getRealMetrics(dm);
        Rect full = new Rect(0, 0, dm.widthPixels, dm.heightPixels);
        try {
            ActivityOptions o = ActivityOptions.makeBasic();
            o.setLaunchBounds(full);
            Bundle bundle = o.toBundle();
            if (method == 0 || method == 1) {
                bundle.putInt("android.activity.windowingMode", 5); // WINDOWING_MODE_FREEFORM
            }
            if (method == 1) {
                try { // Xiaomi MIUI/HyperOS floating-window flag (best effort)
                    Intent.class.getMethod("addMiuiFlags", int.class).invoke(i, 0x2);
                } catch (Throwable ignored) {}
                i.putExtra("android.intent.extra.FREEFORM", true);
            }
            startActivity(i, bundle);
        } catch (Throwable e) {
            Toast.makeText(this, "Failed: " + e, Toast.LENGTH_LONG).show();
        }
    }
}
