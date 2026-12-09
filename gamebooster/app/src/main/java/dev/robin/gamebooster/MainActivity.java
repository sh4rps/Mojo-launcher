package dev.robin.gamebooster;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;

import java.util.*;

public class MainActivity extends Activity {
    static final String[] MODES = {"Balanced", "Performance", "Ultra Performance"};
    static final String[] INFO = {
            "Closes idle background apps once, then opens the game.",
            "Balanced + keeps the CPU awake during play and mutes interruptions (Do Not Disturb, if allowed).",
            "Performance + re-cleans background apps every 30 s while you play."};
    private static final int BG = 0xFF0B1118, CARD = 0xFF151F2B, ACC = 0xFF00E5A0;

    private static final class App { String pkg, name; Drawable icon; boolean game; }
    private final List<App> all = new ArrayList<>(), shown = new ArrayList<>();
    private String selected; private int mode = 1;
    private BaseAdapter adapter; private TextView sel, infoTv; private Button[] modeBtns = new Button[3];

    private GradientDrawable box(int color, int r) { GradientDrawable g = new GradientDrawable(); g.setColor(color); g.setCornerRadius(r); return g; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(BG); root.setPadding(32, 48, 32, 24);
        TextView t = new TextView(this); t.setText("⚡ Game Booster"); t.setTextColor(Color.WHITE); t.setTextSize(24); t.setTypeface(null, 1); root.addView(t);
        TextView st = new TextView(this); st.setText("Pick a game, pick a mode, boost."); st.setTextColor(0xFF8FA3B5); st.setTextSize(13); root.addView(st);

        EditText search = new EditText(this); search.setHint("Search apps / games"); search.setHintTextColor(0xFF6B7C8C); search.setTextColor(Color.WHITE); search.setSingleLine(true);
        search.setBackground(box(CARD, 28)); search.setPadding(36, 20, 36, 20);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2); sp.topMargin = 24; root.addView(search, sp);

        ListView lv = new ListView(this); lv.setDividerHeight(0);
        adapter = new BaseAdapter() {
            public int getCount() { return shown.size(); }
            public Object getItem(int i) { return shown.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View v, ViewGroup p) {
                LinearLayout row = new LinearLayout(MainActivity.this); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(24, 16, 24, 16);
                App a = shown.get(i);
                ImageView iv = new ImageView(MainActivity.this); iv.setImageDrawable(a.icon); row.addView(iv, new LinearLayout.LayoutParams(104, 104));
                TextView n = new TextView(MainActivity.this); n.setText(a.name + (a.game ? "  🎮" : "")); n.setTextColor(Color.WHITE); n.setTextSize(15); n.setPadding(28, 0, 0, 0); row.addView(n);
                boolean on = a.pkg.equals(selected);
                row.setBackground(box(on ? 0x3300E5A0 : Color.TRANSPARENT, 24));
                if (on) ((GradientDrawable) row.getBackground()).setStroke(3, ACC);
                return row;
            }
        };
        lv.setAdapter(adapter);
        lv.setOnItemClickListener((p, v, i, id) -> { selected = shown.get(i).pkg; sel.setText("Selected: " + shown.get(i).name); adapter.notifyDataSetChanged(); });
        root.addView(lv, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout modes = new LinearLayout(this); modes.setPadding(0, 16, 0, 0);
        for (int i = 0; i < 3; i++) {
            final int m = i;
            Button bt = new Button(this); bt.setText(MODES[i]); bt.setAllCaps(false); bt.setTextSize(12); bt.setOnClickListener(v -> { mode = m; refreshModes(); });
            modeBtns[i] = bt; LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f); lp.setMargins(6, 0, 6, 0); modes.addView(bt, lp);
        }
        root.addView(modes);
        infoTv = new TextView(this); infoTv.setTextColor(0xFF8FA3B5); infoTv.setTextSize(12); infoTv.setPadding(8, 12, 8, 8); root.addView(infoTv);
        sel = new TextView(this); sel.setText("No game selected"); sel.setTextColor(Color.WHITE); sel.setTextSize(13); sel.setPadding(8, 0, 8, 8); root.addView(sel);
        Button go = new Button(this); go.setText("BOOST & LAUNCH"); go.setTextColor(BG); go.setTypeface(null, 1); go.setBackground(box(ACC, 40));
        go.setOnClickListener(v -> boost());
        root.addView(go, new LinearLayout.LayoutParams(-1, 140));
        setContentView(root);
        refreshModes();

        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b2, int c) { }
            public void onTextChanged(CharSequence s, int a, int b2, int c) { filter(s.toString()); }
            public void afterTextChanged(Editable s) { }
        });
        new Thread(this::loadApps).start();
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
    }

    private void refreshModes() {
        for (int i = 0; i < 3; i++) { modeBtns[i].setBackground(box(i == mode ? ACC : CARD, 30)); modeBtns[i].setTextColor(i == mode ? BG : Color.WHITE); }
        infoTv.setText(INFO[mode]);
    }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<App> l = new ArrayList<>();
        for (ResolveInfo r : pm.queryIntentActivities(main, 0)) {
            if (r.activityInfo.packageName.equals(getPackageName())) continue;
            App a = new App(); a.pkg = r.activityInfo.packageName; a.name = String.valueOf(r.loadLabel(pm)); a.icon = r.loadIcon(pm);
            try { ApplicationInfo ai = pm.getApplicationInfo(a.pkg, 0); a.game = Build.VERSION.SDK_INT >= 26 ? ai.category == ApplicationInfo.CATEGORY_GAME || (ai.flags & ApplicationInfo.FLAG_IS_GAME) != 0 : (ai.flags & ApplicationInfo.FLAG_IS_GAME) != 0; } catch (Throwable ignored) { }
            l.add(a);
        }
        Collections.sort(l, (x, y) -> x.game != y.game ? (x.game ? -1 : 1) : x.name.compareToIgnoreCase(y.name));
        runOnUiThread(() -> { all.clear(); all.addAll(l); filter(""); });
    }

    private void filter(String q) {
        shown.clear(); q = q.toLowerCase(Locale.ROOT);
        for (App a : all) if (q.isEmpty() || a.name.toLowerCase(Locale.ROOT).contains(q)) shown.add(a);
        adapter.notifyDataSetChanged();
    }

    private void boost() {
        if (selected == null) { Toast.makeText(this, "Select a game first", Toast.LENGTH_SHORT).show(); return; }
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Allow \"Display over other apps\" so the 'activated' badge can show on top of the game", Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
            return;
        }
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (mode >= 1 && !nm.isNotificationPolicyAccessGranted() && !getSharedPreferences("gb", 0).getBoolean("dnd_asked", false)) {
            getSharedPreferences("gb", 0).edit().putBoolean("dnd_asked", true).apply();
            Toast.makeText(this, "Optional: allow Do Not Disturb access to silence pop-ups while gaming. Come back and press Boost again.", Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
            return;
        }
        Intent launch = getPackageManager().getLaunchIntentForPackage(selected);
        if (launch == null) { Toast.makeText(this, "Cannot open this app", Toast.LENGTH_SHORT).show(); return; }
        Intent svc = new Intent(this, BoostService.class).putExtra(BoostService.EXTRA_PKG, selected).putExtra(BoostService.EXTRA_MODE, mode);
        startForegroundService(svc);
        startActivity(launch);
    }
}
