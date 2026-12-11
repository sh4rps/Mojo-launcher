package dev.robin.wificonnect;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.NetworkRequest;
import android.net.wifi.WifiManager;
import android.net.wifi.WifiNetworkSpecifier;
import android.net.wifi.WifiNetworkSuggestion;
import android.net.wifi.WifiConfiguration;
import android.net.NetworkCapabilities;
import android.net.Network;
import android.os.Build;
import android.os.Bundle;
import android.widget.*;
import androidx.core.app.ActivityCompat;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.*;

/** Save Wi-Fi networks (SSID + password) once, then connect to any of them with one tap. */
public class MainActivity extends Activity {
    private SharedPreferences sp;
    private LinearLayout list;
    private EditText ssidBox, passBox;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("wc", MODE_PRIVATE);
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 64, 32, 32);
        scroll.addView(root);

        TextView t = new TextView(this);
        t.setText("Wifi Connect"); t.setTextSize(26); t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        root.addView(t);
        root.addView(sub("Save a network once, then connect to it in one tap."));

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 1);
        }

        LinearLayout addRow = new LinearLayout(this);
        addRow.setOrientation(LinearLayout.VERTICAL);
        ssidBox = new EditText(this); ssidBox.setHint("Wifi name (SSID)");
        passBox = new EditText(this); passBox.setHint("Password (leave empty if open network)");
        passBox.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        addRow.addView(ssidBox); addRow.addView(passBox);
        Button save = new Button(this);
        save.setText("Save network");
        save.setOnClickListener(v -> {
            String s = ssidBox.getText().toString().trim();
            if (s.isEmpty()) { Toast.makeText(this, "Enter the Wifi name", Toast.LENGTH_SHORT).show(); return; }
            saveNetwork(s, passBox.getText().toString());
            ssidBox.setText(""); passBox.setText("");
            refreshList();
        });
        addRow.addView(save);
        root.addView(addRow);

        root.addView(sub("Saved networks (tap Connect):"));
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        root.addView(list);

        Button dataCap = new Button(this);
        dataCap.setText("Set a data limit (uses this phone, no outside server)");
        dataCap.setOnClickListener(v -> startActivity(new Intent(this, DataCapActivity.class)));
        root.addView(dataCap);

        setContentView(scroll);
        refreshList();
    }

    private TextView sub(String s) { TextView v = new TextView(this); v.setText(s); return v; }

    private void saveNetwork(String ssid, String pass) {
        try {
            JSONArray arr = new JSONArray(sp.getString("nets", "[]"));
            for (int i = 0; i < arr.length(); i++) if (arr.getJSONObject(i).getString("ssid").equals(ssid)) arr.remove(i);
            JSONObject o = new JSONObject(); o.put("ssid", ssid); o.put("pass", pass);
            arr.put(o);
            sp.edit().putString("nets", arr.toString()).apply();
        } catch (Exception ignored) {}
    }

    private void refreshList() {
        list.removeAllViews();
        try {
            JSONArray arr = new JSONArray(sp.getString("nets", "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                String ssid = o.getString("ssid"), pass = o.optString("pass", "");
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                TextView name = new TextView(this); name.setText(ssid);
                row.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
                Button connect = new Button(this); connect.setText("Connect");
                connect.setOnClickListener(v -> connect(ssid, pass));
                row.addView(connect);
                Button del = new Button(this); del.setText("X");
                del.setOnClickListener(v -> { removeNetwork(ssid); refreshList(); });
                row.addView(del);
                list.addView(row);
            }
        } catch (Exception ignored) {}
    }

    private void removeNetwork(String ssid) {
        try {
            JSONArray arr = new JSONArray(sp.getString("nets", "[]"));
            JSONArray out = new JSONArray();
            for (int i = 0; i < arr.length(); i++) if (!arr.getJSONObject(i).getString("ssid").equals(ssid)) out.put(arr.getJSONObject(i));
            sp.edit().putString("nets", out.toString()).apply();
        } catch (Exception ignored) {}
    }

    private void connect(String ssid, String pass) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            WifiNetworkSpecifier.Builder b = new WifiNetworkSpecifier.Builder().setSsid(ssid);
            if (!pass.isEmpty()) b.setWpa2Passphrase(pass);
            NetworkRequest req = new NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                    .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .setNetworkSpecifier(b.build())
                    .build();
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            cm.requestNetwork(req, new ConnectivityManager.NetworkCallback() {
                @Override public void onAvailable(Network network) {
                    runOnUiThread(() -> { cm.bindProcessToNetwork(network); Toast.makeText(MainActivity.this, "Connected to " + ssid, Toast.LENGTH_SHORT).show(); });
                }
                @Override public void onUnavailable() {
                    runOnUiThread(() -> Toast.makeText(MainActivity.this, "Could not connect - check the password or that the network is in range", Toast.LENGTH_LONG).show());
                }
            });
            Toast.makeText(this, "Connecting to " + ssid + " ...", Toast.LENGTH_SHORT).show();
        } else {
            WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
            WifiConfiguration conf = new WifiConfiguration();
            conf.SSID = "\"" + ssid + "\"";
            if (pass.isEmpty()) conf.allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE);
            else conf.preSharedKey = "\"" + pass + "\"";
            int id = wm.addNetwork(conf);
            wm.enableNetwork(id, true);
            wm.reconnect();
            Toast.makeText(this, "Connecting to " + ssid + " ...", Toast.LENGTH_SHORT).show();
        }
    }
}
