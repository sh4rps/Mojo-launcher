package dev.robin.ytlive;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.*;

public class MainActivity extends Activity {
    private Prefs prefs;
    private TextView status;
    private OAuthDeviceFlow flow;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 64, 32, 32);

        TextView t = new TextView(this);
        t.setText("YT Live"); t.setTextSize(28); t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        root.addView(t);

        status = new TextView(this);
        root.addView(status);

        Button link = new Button(this);
        link.setText("Link YouTube account");
        link.setOnClickListener(v -> linkAccount());
        root.addView(link);

        Button unlink = new Button(this);
        unlink.setText("Unlink account");
        unlink.setOnClickListener(v -> { prefs.clearTokens(); refreshStatus(); });
        root.addView(unlink);

        Button settings = new Button(this);
        settings.setText("Settings");
        settings.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        root.addView(settings);

        Button live = new Button(this);
        live.setText("Go Live");
        live.setOnClickListener(v -> {
            if (prefs.accessToken() == null) { Toast.makeText(this, "Link your YouTube account first", Toast.LENGTH_LONG).show(); return; }
            if (prefs.clientId().isEmpty()) { Toast.makeText(this, "Add your Client ID/Secret in Settings first", Toast.LENGTH_LONG).show(); return; }
            startActivity(new Intent(this, GoLiveActivity.class));
        });
        root.addView(live);

        setContentView(root);
        refreshStatus();
    }

    @Override protected void onResume() { super.onResume(); refreshStatus(); }

    private void refreshStatus() {
        if (prefs.accessToken() != null) {
            String ch = prefs.channelTitle();
            status.setText(ch.isEmpty() ? "Linked" : "Linked: " + ch);
        } else {
            status.setText(prefs.clientId().isEmpty() ? "Not set up yet - add your Client ID/Secret in Settings" : "Not linked");
        }
    }

    private void linkAccount() {
        String id = prefs.clientId(), secret = prefs.clientSecret();
        if (id.isEmpty() || secret.isEmpty()) { Toast.makeText(this, "Add your Client ID/Secret in Settings first", Toast.LENGTH_LONG).show(); return; }
        status.setText("Starting...");
        flow = new OAuthDeviceFlow();
        flow.start(id, secret, new OAuthDeviceFlow.Callback() {
            @Override public void onCode(String userCode, String verificationUrl) {
                status.setText("Open " + verificationUrl + " and enter code: " + userCode);
                new AlertDialogHelper(MainActivity.this).show("Link YouTube account",
                        "Open this page and enter the code:\n\n" + verificationUrl + "\n\nCode: " + userCode,
                        () -> { try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(verificationUrl))); } catch (Exception ignored) {} });
            }
            @Override public void onSuccess(String accessToken, String refreshToken) {
                prefs.setTokens(accessToken, refreshToken);
                status.setText("Linked - fetching channel...");
                new Thread(() -> {
                    try {
                        String ch = YouTubeApi.channelTitle(accessToken);
                        prefs.setChannelTitle(ch);
                        runOnUiThread(() -> { status.setText("Linked: " + ch); });
                    } catch (Exception e) {
                        runOnUiThread(() -> status.setText("Linked (could not read channel name: " + e.getMessage() + ")"));
                    }
                }).start();
            }
            @Override public void onError(String message) {
                status.setText("Error: " + message);
                Toast.makeText(MainActivity.this, "Link failed: " + message, Toast.LENGTH_LONG).show();
            }
        });
    }

    @Override protected void onDestroy() { super.onDestroy(); if (flow != null) flow.cancel(); }
}
