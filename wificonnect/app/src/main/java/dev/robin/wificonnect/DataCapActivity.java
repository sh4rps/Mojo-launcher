package dev.robin.wificonnect;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.TrafficStats;
import android.net.VpnService;
import android.os.Bundle;
import android.widget.*;

/**
 * A simple, honest data cap: tracks bytes used on this phone (TrafficStats) since the cap was set,
 * and once the limit is crossed it turns on a local VpnService that drops all network packets until
 * you reset it. Nothing leaves the phone and no outside server is involved - this is the same trick
 * several "data saver" / "parental control" apps use, it is not a workaround for a carrier limit.
 */
public class DataCapActivity extends Activity {
    private SharedPreferences sp;
    private TextView usage;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("wc", MODE_PRIVATE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 64, 32, 32);

        TextView t = new TextView(this);
        t.setText("Data limit"); t.setTextSize(24); t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        root.addView(t);
        TextView info = new TextView(this);
        info.setText("Tracks data used on THIS phone and cuts network access once you cross the limit you set. This does not change your carrier's plan or any other device's Wifi.");
        root.addView(info);

        usage = new TextView(this);
        root.addView(usage);

        final EditText mb = new EditText(this);
        mb.setHint("Limit in MB (e.g. 500)");
        mb.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        root.addView(mb);

        Button setCap = new Button(this);
        setCap.setText("Start tracking with this limit");
        setCap.setOnClickListener(v -> {
            String s = mb.getText().toString().trim();
            if (s.isEmpty()) { Toast.makeText(this, "Enter a limit in MB", Toast.LENGTH_SHORT).show(); return; }
            long limitBytes = Long.parseLong(s) * 1024L * 1024L;
            sp.edit().putLong("capBytes", limitBytes)
                    .putLong("baseRx", TrafficStats.getTotalRxBytes())
                    .putLong("baseTx", TrafficStats.getTotalTxBytes())
                    .putBoolean("capOn", true).apply();
            Toast.makeText(this, "Tracking started", Toast.LENGTH_SHORT).show();
            refresh();
        });
        root.addView(setCap);

        Button reset = new Button(this);
        reset.setText("Reset / turn off the limit");
        reset.setOnClickListener(v -> {
            sp.edit().putBoolean("capOn", false).apply();
            stopService(new Intent(this, DataCapVpnService.class));
            Toast.makeText(this, "Limit turned off", Toast.LENGTH_SHORT).show();
            refresh();
        });
        root.addView(reset);

        setContentView(root);
        refresh();
    }

    @Override protected void onResume() { super.onResume(); refresh(); }

    private void refresh() {
        boolean on = sp.getBoolean("capOn", false);
        if (!on) { usage.setText("No limit set."); return; }
        long base = sp.getLong("baseRx", 0) + sp.getLong("baseTx", 0);
        long now = TrafficStats.getTotalRxBytes() + TrafficStats.getTotalTxBytes();
        long used = Math.max(0, now - base);
        long cap = sp.getLong("capBytes", 0);
        usage.setText("Used: " + (used / 1024 / 1024) + " MB of " + (cap / 1024 / 1024) + " MB");
        if (used >= cap) {
            Intent prep = VpnService.prepare(this);
            if (prep != null) startActivityForResult(prep, 2);
            else startService(new Intent(this, DataCapVpnService.class));
            Toast.makeText(this, "Limit reached - network access is now blocked until you reset it", Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onActivityResult(int rq, int rc, Intent data) {
        super.onActivityResult(rq, rc, data);
        if (rq == 2 && rc == RESULT_OK) startService(new Intent(this, DataCapVpnService.class));
    }
}
