package com.robin.netbooster;

import android.Manifest;
import android.app.AppOpsManager;
import android.app.usage.NetworkStats;
import android.app.usage.NetworkStatsManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * This is honest about what it does: there is no software trick that adds bandwidth your
 * connection doesn't have. What this gives you instead: a real speed test, real connection
 * details, which installed apps are actually eating your data, and a couple of settings
 * shortcuts (Private DNS) that can genuinely help in some situations.
 */
public class MainActivity extends AppCompatActivity {

    private static final int REQ_LOCATION = 1;

    private TextView downloadResult;
    private TextView pingResult;
    private TextView networkInfoText;
    private TextView dataUsageText;
    private Button runSpeedTestBtn;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        downloadResult = findViewById(R.id.downloadResult);
        pingResult = findViewById(R.id.pingResult);
        networkInfoText = findViewById(R.id.networkInfoText);
        dataUsageText = findViewById(R.id.dataUsageText);
        runSpeedTestBtn = findViewById(R.id.runSpeedTestBtn);
        Button openDnsSettingsBtn = findViewById(R.id.openDnsSettingsBtn);
        Button grantUsageAccessBtn = findViewById(R.id.grantUsageAccessBtn);

        runSpeedTestBtn.setOnClickListener(v -> runSpeedTest());

        openDnsSettingsBtn.setOnClickListener(v -> {
            // There's no public SDK constant for the Private DNS screen specifically, so we use
            // the documented action-string directly; if that screen doesn't exist on this OEM's
            // build, fall back to the general network settings screen.
            try {
                startActivity(new Intent("android.settings.NETWORK_PROVIDER_SETTINGS"));
            } catch (ActivityNotFoundException e) {
                try {
                    startActivity(new Intent(Settings.ACTION_WIRELESS_SETTINGS));
                } catch (Exception ignored) {
                    Toast.makeText(this, "Settings screen not available on this device", Toast.LENGTH_SHORT).show();
                }
            }
        });

        grantUsageAccessBtn.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
            } catch (Exception e) {
                Toast.makeText(this, "Couldn't open usage access settings", Toast.LENGTH_SHORT).show();
            }
        });

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, REQ_LOCATION);
        }

        loadNetworkInfo();
        loadDataUsage();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // user may have just come back from the usage-access or DNS settings screen
        loadNetworkInfo();
        loadDataUsage();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_LOCATION) loadNetworkInfo();
    }

    // ---------- Speed test ----------

    private void runSpeedTest() {
        runSpeedTestBtn.setEnabled(false);
        downloadResult.setText("Download: testing...");
        pingResult.setText("Ping: testing...");
        new Thread(() -> {
            double mbps = measureDownloadSpeed();
            long ping = measurePing();
            runOnUiThread(() -> {
                downloadResult.setText(mbps > 0
                        ? String.format(Locale.US, "Download: %.1f Mbps", mbps)
                        : "Download: failed (check connection)");
                pingResult.setText(ping >= 0 ? "Ping: " + ping + " ms" : "Ping: failed");
                runSpeedTestBtn.setEnabled(true);
            });
        }).start();
    }

    private double measureDownloadSpeed() {
        HttpURLConnection conn = null;
        try {
            URL url = new URL("https://speed.cloudflare.com/__down?bytes=15000000");
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(15000);
            conn.setRequestProperty("Connection", "close");
            InputStream in = conn.getInputStream();
            byte[] buf = new byte[65536];
            long total = 0;
            long start = System.nanoTime();
            int read;
            while ((read = in.read(buf)) != -1) {
                total += read;
                if (System.nanoTime() - start > 10_000_000_000L) break; // cap the test at 10s
            }
            long elapsedNanos = System.nanoTime() - start;
            in.close();
            double seconds = elapsedNanos / 1_000_000_000.0;
            if (seconds <= 0 || total <= 0) return -1;
            double bits = total * 8.0;
            return (bits / seconds) / 1_000_000.0;
        } catch (Exception e) {
            return -1;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private long measurePing() {
        long[] times = new long[3];
        int ok = 0;
        for (int i = 0; i < 3; i++) {
            try (Socket socket = new Socket()) {
                long start = System.nanoTime();
                socket.connect(new InetSocketAddress("1.1.1.1", 443), 3000);
                times[ok++] = (System.nanoTime() - start) / 1_000_000;
            } catch (Exception ignored) { }
        }
        if (ok == 0) return -1;
        long sum = 0;
        for (int i = 0; i < ok; i++) sum += times[i];
        return sum / ok;
    }

    // ---------- Network info ----------

    private void loadNetworkInfo() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        Network active = cm == null ? null : cm.getActiveNetwork();
        if (active == null) {
            networkInfoText.setText("Not connected.");
            return;
        }
        NetworkCapabilities caps = cm.getNetworkCapabilities(active);
        LinkProperties props = cm.getLinkProperties(active);
        StringBuilder sb = new StringBuilder();

        if (caps != null) {
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                sb.append("Connected via: WiFi\n");
                WifiManager wm = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                WifiInfo info = wm == null ? null : wm.getConnectionInfo();
                if (info != null) {
                    String ssid = info.getSSID();
                    if (ssid != null) ssid = ssid.replace("\"", "");
                    sb.append("SSID: ").append(ssid == null || ssid.contains("unknown") ? "(grant location permission to see this)" : ssid).append("\n");
                    sb.append("Signal: ").append(info.getRssi()).append(" dBm\n");
                    sb.append("Link speed: ").append(info.getLinkSpeed()).append(" Mbps\n");
                    sb.append("Band: ").append(info.getFrequency() > 4900 ? "5 GHz" : "2.4 GHz").append("\n");
                }
            } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                sb.append("Connected via: Mobile data\n");
                int signal = caps.getSignalStrength();
                if (signal != NetworkCapabilities.SIGNAL_STRENGTH_UNSPECIFIED) {
                    sb.append("Signal strength: ").append(signal).append("\n");
                }
            } else {
                sb.append("Connected via: other network\n");
            }
        }

        if (props != null) {
            List<InetAddress> dns = props.getDnsServers();
            if (dns != null && !dns.isEmpty()) {
                sb.append("DNS: ");
                for (InetAddress a : dns) sb.append(a.getHostAddress()).append(" ");
                sb.append("\n");
            }
        }

        networkInfoText.setText(sb.length() == 0 ? "No details available." : sb.toString().trim());
    }

    // ---------- Data usage ----------

    private void loadDataUsage() {
        if (!hasUsageAccess()) {
            dataUsageText.setText("Not granted yet - tap 'Grant usage access' below, enable Net Booster in that list, then come back here.");
            return;
        }
        dataUsageText.setText("Loading...");
        new Thread(() -> {
            try {
                NetworkStatsManager nsm = (NetworkStatsManager) getSystemService(Context.NETWORK_STATS_SERVICE);
                Calendar cal = Calendar.getInstance();
                cal.set(Calendar.HOUR_OF_DAY, 0);
                cal.set(Calendar.MINUTE, 0);
                cal.set(Calendar.SECOND, 0);
                cal.set(Calendar.MILLISECOND, 0);
                long start = cal.getTimeInMillis();
                long end = System.currentTimeMillis();

                Map<Integer, Long> totals = new HashMap<>();
                NetworkStats stats = nsm.querySummary(ConnectivityManager.TYPE_WIFI, null, start, end);
                NetworkStats.Bucket bucket = new NetworkStats.Bucket();
                while (stats.hasNextBucket()) {
                    stats.getNextBucket(bucket);
                    long total = bucket.getRxBytes() + bucket.getTxBytes();
                    totals.merge(bucket.getUid(), total, Long::sum);
                }
                stats.close();

                List<Map.Entry<Integer, Long>> sorted = new ArrayList<>(totals.entrySet());
                sorted.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));

                StringBuilder sb = new StringBuilder();
                PackageManager pm = getPackageManager();
                int count = 0;
                for (Map.Entry<Integer, Long> e : sorted) {
                    if (count >= 6) break;
                    double mb = e.getValue() / (1024.0 * 1024.0);
                    if (mb < 0.05) continue;
                    sb.append(String.format(Locale.US, "%s - %.1f MB\n", uidLabel(pm, e.getKey()), mb));
                    count++;
                }
                String result = sb.length() == 0 ? "No significant WiFi usage recorded today yet." : sb.toString().trim();
                runOnUiThread(() -> dataUsageText.setText(result));
            } catch (Exception e) {
                runOnUiThread(() -> dataUsageText.setText("Couldn't read usage: " + e.getMessage()));
            }
        }).start();
    }

    private String uidLabel(PackageManager pm, int uid) {
        String[] pkgs = pm.getPackagesForUid(uid);
        if (pkgs == null || pkgs.length == 0) {
            if (uid == android.os.Process.SYSTEM_UID) return "Android System";
            return "uid " + uid;
        }
        try {
            ApplicationInfo ai = pm.getApplicationInfo(pkgs[0], 0);
            return pm.getApplicationLabel(ai).toString();
        } catch (Exception e) {
            return pkgs[0];
        }
    }

    private boolean hasUsageAccess() {
        AppOpsManager appOps = (AppOpsManager) getSystemService(Context.APP_OPS_SERVICE);
        if (appOps == null) return false;
        int mode;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            mode = appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), getPackageName());
        } else {
            mode = appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), getPackageName());
        }
        return mode == AppOpsManager.MODE_ALLOWED;
    }
}
