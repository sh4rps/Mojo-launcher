package dev.robin.robinsbot;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Window;
import android.database.Cursor;
import android.provider.OpenableColumns;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

/** Robinsbot: the control panel (assets/index.html) inside a WebView. It talks to the GitHub API directly. */
public class MainActivity extends Activity {
    private WebView web;
    private Uri picked;
    private long pickedSize;
    private static final int PICK = 41;

    /** Called from the page: pick a file, then upload it to a GitHub release (done here so there is no CORS and no memory copy). */
    public class Native {
        @JavascriptInterface public void pick() {
            runOnUiThread(() -> {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("*/*");
                startActivityForResult(i, PICK);
            });
        }
        @JavascriptInterface public void upload(final String token, final String repo, final String relId, final String name) {
            final Uri u = picked; final long size = pickedSize;
            if (u == null) { js("onUpDone", "", "no file picked"); return; }
            new Thread(() -> {
                try {
                    URL url = new URL("https://uploads.github.com/repos/" + repo + "/releases/" + relId + "/assets?name=" + URLEncoder.encode(name, "UTF-8"));
                    HttpURLConnection c = (HttpURLConnection) url.openConnection();
                    c.setRequestMethod("POST");
                    c.setDoOutput(true);
                    if (size > 0) c.setFixedLengthStreamingMode(size); else c.setChunkedStreamingMode(1 << 16);
                    c.setRequestProperty("Authorization", "Bearer " + token);
                    c.setRequestProperty("Accept", "application/vnd.github+json");
                    c.setRequestProperty("Content-Type", "application/octet-stream");
                    c.setConnectTimeout(30000); c.setReadTimeout(0);
                    try (InputStream in = getContentResolver().openInputStream(u); OutputStream o = c.getOutputStream()) {
                        byte[] buf = new byte[1 << 16]; long done = 0; int n; int last = -1;
                        while ((n = in.read(buf)) > 0) {
                            o.write(buf, 0, n); done += n;
                            int pct = size > 0 ? (int) (done * 100 / size) : 0;
                            if (pct != last) { last = pct; js("onUpProgress", String.valueOf(pct), ""); }
                        }
                    }
                    int code = c.getResponseCode();
                    InputStream r = code < 400 ? c.getInputStream() : c.getErrorStream();
                    java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                    byte[] b2 = new byte[4096]; int k; while (r != null && (k = r.read(b2)) > 0) bo.write(b2, 0, k);
                    String body = bo.toString("UTF-8");
                    if (code < 300) js("onUpDone", body, ""); else js("onUpDone", "", code + " " + body);
                } catch (Exception e) { js("onUpDone", "", String.valueOf(e)); }
            }).start();
        }
    }

    private void js(String fn, String a, String b) {
        final String call = fn + "(" + org.json.JSONObject.quote(a) + "," + org.json.JSONObject.quote(b) + ")";
        runOnUiThread(() -> web.evaluateJavascript(call, null));
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != PICK || res != RESULT_OK || data == null || data.getData() == null) return;
        picked = data.getData(); pickedSize = -1;
        String name = "file";
        try (Cursor c = getContentResolver().query(picked, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME), si = c.getColumnIndex(OpenableColumns.SIZE);
                if (ni >= 0) name = c.getString(ni);
                if (si >= 0 && !c.isNull(si)) pickedSize = c.getLong(si);
            }
        } catch (Exception ignored) { }
        js("onPicked", name, String.valueOf(pickedSize));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Window w = getWindow();
        w.setStatusBarColor(Color.parseColor("#1f7a4d"));
        web = new WebView(this);
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);          // keeps your settings and token between launches
        s.setAllowFileAccess(true);
        web.addJavascriptInterface(new Native(), "Native");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if ("file".equals(u.getScheme())) return false;
                startActivity(new Intent(Intent.ACTION_VIEW, u));   // GitHub links open in the browser / GitHub app
                return true;
            }
        });
        if (b == null) web.loadUrl("file:///android_asset/index.html"); else web.restoreState(b);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) { super.onSaveInstanceState(out); web.saveState(out); }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack(); else super.onBackPressed();
    }
}
