package dev.robin.cloudpc;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Starts/stops the "Cloud PC" GitHub Actions workflow and shows its desktop (noVNC over a Cloudflare quick tunnel). */
public class MainActivity extends Activity {
    private static final String REPO = "sh4rps/Mojo-launcher";
    private static final String WORKFLOW = "cloudpc.yml";
    private final Handler ui = new Handler(Looper.getMainLooper());
    private SharedPreferences sp;
    private EditText token, hours;
    private TextView status;
    private Button start, connect, stop;
    private WebView web;
    private volatile boolean polling = false;
    private volatile long runId = 0;
    private String url = "";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("cloudpc", MODE_PRIVATE);
        buildUi();
        refresh();
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private void buildUi() {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(0xFF111114);
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(20), dp(40), dp(20), dp(24));
        sv.addView(c);
        TextView t = tv("Robin Cloud PC", 26, Color.WHITE);
        c.addView(t);
        c.addView(tv("A Linux desktop (XFCE, Chrome, Firefox) running on a GitHub Actions machine. Max about 5.5 hours per session, then it shuts down and everything on it is deleted.", 13, 0xFFAAAAAA));
        c.addView(tv("\nGitHub token (needs Actions: read & write on " + REPO + ")", 13, Color.WHITE));
        token = new EditText(this);
        token.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        token.setText(sp.getString("token", ""));
        token.setTextColor(Color.WHITE);
        token.setHint("github_pat_...");
        c.addView(token);
        c.addView(tv("Session length (hours, 1 - 5.5)", 13, Color.WHITE));
        hours = new EditText(this);
        hours.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        hours.setText(sp.getString("hours", "5"));
        hours.setTextColor(Color.WHITE);
        c.addView(hours);
        status = tv("", 14, 0xFF7FD6FF);
        status.setPadding(0, dp(14), 0, dp(10));
        c.addView(status);
        start = btn("Start PC", 0xFFE8590C, new View.OnClickListener() { public void onClick(View v) { doStart(); } });
        connect = btn("Open desktop", 0xFF2B8A3E, new View.OnClickListener() { public void onClick(View v) { openDesktop(); } });
        stop = btn("Stop PC", 0xFFC92A2A, new View.OnClickListener() { public void onClick(View v) { doStop(); } });
        c.addView(start); c.addView(connect); c.addView(stop);
        c.addView(tv("\nFirst time: in the repo's Settings > Secrets > Actions add a secret CLOUDPC_PASSWORD (the desktop password, 6-8 characters). noVNC asks for it when you open the desktop.", 12, 0xFF888888));
        setContentView(sv);
    }

    private TextView tv(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        return t;
    }

    private Button btn(String s, int color, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s); b.setTextColor(Color.WHITE); b.setBackgroundColor(color);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        lp.topMargin = dp(8);
        b.setLayoutParams(lp);
        return b;
    }

    private void say(final String s) { ui.post(new Runnable() { public void run() { status.setText(s); } }); }

    private void refresh() {
        saveFields();
        if (token.getText().toString().trim().isEmpty()) { status.setText("Add your GitHub token first."); return; }
        new Thread(new Runnable() { public void run() { checkExisting(); } }).start();
    }

    private void saveFields() {
        sp.edit().putString("token", token.getText().toString().trim()).putString("hours", hours.getText().toString().trim()).apply();
    }

    /** If a session is already running, pick it up instead of starting another. */
    private void checkExisting() {
        try {
            JSONObject r = latestRun();
            if (r != null && "in_progress".equals(r.optString("status")) || r != null && "queued".equals(r.optString("status"))) {
                runId = r.getLong("id");
                say("A PC session is already running. Finding its address...");
                startPolling();
            } else {
                say("PC is off. Press Start PC.");
            }
        } catch (Exception e) { say("Could not reach GitHub: " + e.getMessage()); }
    }

    private void doStart() {
        saveFields();
        final String tk = token.getText().toString().trim();
        if (tk.isEmpty()) { say("Add your GitHub token first."); return; }
        double h;
        try { h = Double.parseDouble(hours.getText().toString().trim()); } catch (Exception e) { h = 5; }
        if (h < 1) h = 1; if (h > 5.5) h = 5.5;
        final String hs = String.valueOf(h);
        say("Starting the PC...");
        new Thread(new Runnable() { public void run() {
            try {
                JSONObject cur = latestRun();
                if (cur != null && ("in_progress".equals(cur.optString("status")) || "queued".equals(cur.optString("status")))) {
                    runId = cur.getLong("id"); say("Already running. Finding its address..."); startPolling(); return;
                }
                JSONObject body = new JSONObject().put("ref", "main").put("inputs", new JSONObject().put("hours", hs));
                int code = http("POST", "/repos/" + REPO + "/actions/workflows/" + WORKFLOW + "/dispatches", body.toString(), null);
                if (code != 204) { say("GitHub refused the start (HTTP " + code + "). Check the token has Actions write permission."); return; }
                runId = 0;
                say("Machine is starting (about 1-2 minutes)...");
                startPolling();
            } catch (Exception e) { say("Error: " + e.getMessage()); }
        } }).start();
    }

    private void doStop() {
        new Thread(new Runnable() { public void run() {
            try {
                if (runId == 0) { JSONObject r = latestRun(); if (r != null) runId = r.getLong("id"); }
                if (runId != 0) http("POST", "/repos/" + REPO + "/actions/runs/" + runId + "/cancel", "", null);
                polling = false; url = "";
                say("Stop sent. The PC will shut down in a moment.");
            } catch (Exception e) { say("Error: " + e.getMessage()); }
        } }).start();
    }

    private void startPolling() {
        if (polling) return;
        polling = true;
        new Thread(new Runnable() { public void run() {
            long began = System.currentTimeMillis();
            while (polling && System.currentTimeMillis() - began < 15 * 60 * 1000L) {
                try {
                    JSONObject r = latestRun();
                    if (r != null) {
                        runId = r.getLong("id");
                        String st = r.optString("status");
                        if ("completed".equals(st)) { say("The PC session ended (" + r.optString("conclusion") + "). If it failed straight away, check the CLOUDPC_PASSWORD secret exists."); polling = false; return; }
                        String found = findUrl(runId);
                        if (found != null) { url = found; say("PC is ON. Press Open desktop."); polling = false; return; }
                        say("Machine is starting... (" + st + ")");
                    }
                } catch (Exception e) { say("Waiting... " + e.getMessage()); }
                try { Thread.sleep(5000); } catch (InterruptedException ignore) { }
            }
            polling = false;
        } }).start();
    }

    private JSONObject latestRun() throws Exception {
        String r = httpGet("/repos/" + REPO + "/actions/workflows/" + WORKFLOW + "/runs?per_page=1");
        JSONArray a = new JSONObject(r).optJSONArray("workflow_runs");
        return (a != null && a.length() > 0) ? a.getJSONObject(0) : null;
    }

    private String findUrl(long id) throws Exception {
        JSONArray jobs = new JSONObject(httpGet("/repos/" + REPO + "/actions/runs/" + id + "/jobs")).optJSONArray("jobs");
        if (jobs == null) return null;
        Pattern p = Pattern.compile("https://[a-z0-9-]+\\.trycloudflare\\.com");
        for (int i = 0; i < jobs.length(); i++) {
            long jid = jobs.getJSONObject(i).getLong("id");
            JSONArray an = new JSONArray(httpGet("/repos/" + REPO + "/check-runs/" + jid + "/annotations"));
            for (int k = 0; k < an.length(); k++) {
                String m = an.getJSONObject(k).optString("message");
                if (!m.contains("CLOUDPC_URL")) continue;
                Matcher mm = p.matcher(m);
                if (mm.find()) return mm.group();
            }
        }
        return null;
    }

    private String httpGet(String path) throws Exception {
        final String[] out = new String[1];
        int code = http("GET", path, null, out);
        if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
        return out[0];
    }

    /** Mobile networks sometimes stall on the first request: retry a few times with longer timeouts. */
    private int http(String method, String path, String body, String[] out) throws Exception {
        Exception last = null;
        for (int i = 0; i < 3; i++) {
            try { return http1(method, path, body, out); }
            catch (java.io.IOException e) { last = e; try { Thread.sleep(1500); } catch (InterruptedException ignored) { } }
        }
        throw new Exception("No answer from GitHub (" + last.getMessage() + "). Check your internet and try again.");
    }

    private int http1(String method, String path, String body, String[] out) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL("https://api.github.com" + path).openConnection();
        c.setRequestMethod(method);
        c.setConnectTimeout(25000); c.setReadTimeout(45000);
        c.setRequestProperty("Authorization", "Bearer " + token.getText().toString().trim());
        c.setRequestProperty("Accept", "application/vnd.github+json");
        c.setRequestProperty("User-Agent", "RobinCloudPC");
        if (body != null && !"GET".equals(method)) {
            c.setDoOutput(true);
            OutputStream os = c.getOutputStream();
            os.write(body.getBytes("UTF-8")); os.close();
        }
        int code = c.getResponseCode();
        if (out != null) {
            BufferedReader br = new BufferedReader(new InputStreamReader(code >= 400 ? c.getErrorStream() : c.getInputStream()));
            StringBuilder sb = new StringBuilder(); String line;
            while ((line = br.readLine()) != null) sb.append(line);
            out[0] = sb.toString();
        }
        c.disconnect();
        return code;
    }

    private void openDesktop() {
        if (url.isEmpty()) { say("No running PC found yet. Press Start PC, or wait for it to finish starting."); return; }
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true);
        s.setLoadWithOverviewMode(true); s.setUseWideViewPort(true);
        web.setWebViewClient(new WebViewClient());
        web.loadUrl(url + "/vnc.html?autoconnect=1&resize=scale&reconnect=1&reconnect_delay=2000");
        setContentView(web);
    }

    @Override public void onBackPressed() {
        if (web != null) { web.destroy(); web = null; buildUi(); refresh(); return; }
        super.onBackPressed();
    }
}
