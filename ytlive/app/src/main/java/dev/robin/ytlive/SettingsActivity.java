package dev.robin.ytlive;

import android.app.Activity;
import android.os.Bundle;
import android.widget.*;

public class SettingsActivity extends Activity {
    private Prefs prefs;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 48, 32, 48);
        scroll.addView(root);

        title(root, "YouTube API credentials");
        sub(root, "From your own Google Cloud Console project (OAuth client, type: Desktop app). Needed once before you can link your account.");
        final EditText idBox = new EditText(this); idBox.setHint("Client ID"); idBox.setText(prefs.clientId());
        final EditText secretBox = new EditText(this); secretBox.setHint("Client Secret"); secretBox.setText(prefs.clientSecret());
        root.addView(idBox); root.addView(secretBox);
        Button save = new Button(this); save.setText("Save credentials");
        save.setOnClickListener(v -> { prefs.setCreds(idBox.getText().toString().trim(), secretBox.getText().toString().trim()); Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show(); });
        root.addView(save);

        title(root, "Streaming quality");
        final String[] qualities = {"360p", "480p", "720p", "1080p"};
        final TextView qLabel = new TextView(this); qLabel.setText("Quality: " + qualities[prefs.quality()]);
        root.addView(qLabel);
        SeekBar qBar = new SeekBar(this); qBar.setMax(3); qBar.setProgress(prefs.quality());
        qBar.setOnSeekBarChangeListener(seek((p) -> { prefs.setQuality(p); qLabel.setText("Quality: " + qualities[p]); }));
        root.addView(qBar);

        title(root, "Audio");
        final TextView aLabel = new TextView(this); aLabel.setText("Audio bitrate: " + prefs.audioBitrateKbps() + " kbps");
        root.addView(aLabel);
        SeekBar aBar = new SeekBar(this); aBar.setMax(3); // 64,96,128,192
        int[] kbpsSteps = {64, 96, 128, 192};
        int startIdx = 2; for (int i = 0; i < kbpsSteps.length; i++) if (kbpsSteps[i] == prefs.audioBitrateKbps()) startIdx = i;
        aBar.setProgress(startIdx);
        aBar.setOnSeekBarChangeListener(seek((p) -> { prefs.setAudioBitrateKbps(kbpsSteps[p]); aLabel.setText("Audio bitrate: " + kbpsSteps[p] + " kbps"); }));
        root.addView(aBar);

        title(root, "Floating overlay");
        final TextView opLabel = new TextView(this); opLabel.setText("Opacity: " + Math.round(prefs.overlayOpacity() * 100) + "%");
        root.addView(opLabel);
        SeekBar opBar = new SeekBar(this); opBar.setMax(100); opBar.setProgress(Math.round(prefs.overlayOpacity() * 100));
        opBar.setOnSeekBarChangeListener(seek((p) -> { prefs.setOverlayOpacity(p / 100f); opLabel.setText("Opacity: " + p + "%"); }));
        root.addView(opBar);

        final TextView szLabel = new TextView(this); szLabel.setText("Size: " + Math.round(prefs.overlaySizeDp()) + " dp");
        root.addView(szLabel);
        SeekBar szBar = new SeekBar(this); szBar.setMax(100); szBar.setProgress(Math.round(prefs.overlaySizeDp()) - 40);
        szBar.setOnSeekBarChangeListener(seek((p) -> { float v = 40 + p; prefs.setOverlaySizeDp(v); szLabel.setText("Size: " + Math.round(v) + " dp"); }));
        root.addView(szBar);

        setContentView(scroll);
    }

    private void title(LinearLayout root, String s) { TextView t = new TextView(this); t.setText(s); t.setTextSize(20); t.setPadding(0, 32, 0, 4); root.addView(t); }
    private void sub(LinearLayout root, String s) { TextView t = new TextView(this); t.setText(s); root.addView(t); }

    private interface OnProgress { void run(int p); }
    private SeekBar.OnSeekBarChangeListener seek(OnProgress p) {
        return new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int prog, boolean u) { p.run(prog); }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        };
    }
}
