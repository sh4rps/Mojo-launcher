package dev.robin.ytlive;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Calendar;

public class GoLiveActivity extends Activity {
    private static final int REQ_THUMB = 1, REQ_OVERLAY = 2;
    private Prefs prefs;
    private EditText titleBox;
    private RadioButton vertical, horizontal;
    private Switch scheduleSwitch;
    private TextView scheduleText, thumbText;
    private Button startBtn;
    private Uri thumbUri;
    private Calendar scheduledAt;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 48, 32, 48);
        scroll.addView(root);

        TextView t = new TextView(this); t.setText("Go Live"); t.setTextSize(26);
        root.addView(t);

        titleBox = new EditText(this);
        titleBox.setHint("Live stream title");
        root.addView(titleBox);

        TextView orientLabel = new TextView(this); orientLabel.setText("Orientation");
        root.addView(orientLabel);
        RadioGroup orient = new RadioGroup(this); orient.setOrientation(RadioGroup.HORIZONTAL);
        horizontal = new RadioButton(this); horizontal.setText("Horizontal"); horizontal.setChecked(true);
        vertical = new RadioButton(this); vertical.setText("Vertical");
        orient.addView(horizontal); orient.addView(vertical);
        root.addView(orient);

        thumbText = new TextView(this); thumbText.setText("No thumbnail chosen");
        root.addView(thumbText);
        Button pickThumb = new Button(this); pickThumb.setText("Choose thumbnail");
        pickThumb.setOnClickListener(v -> startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), REQ_THUMB));
        root.addView(pickThumb);

        LinearLayout schedRow = new LinearLayout(this);
        TextView schedLabel = new TextView(this); schedLabel.setText("Schedule for later");
        scheduleSwitch = new Switch(this);
        schedRow.addView(schedLabel); schedRow.addView(scheduleSwitch);
        root.addView(schedRow);

        scheduleText = new TextView(this); scheduleText.setText("Starts immediately");
        root.addView(scheduleText);
        Button pickTime = new Button(this); pickTime.setText("Pick date & time");
        pickTime.setOnClickListener(v -> pickDateTime());
        root.addView(pickTime);
        scheduleSwitch.setOnCheckedChangeListener((btn, checked) -> {
            if (!checked) { scheduledAt = null; scheduleText.setText("Starts immediately"); }
        });

        startBtn = new Button(this);
        startBtn.setText("Start Live");
        startBtn.setOnClickListener(v -> startLive());
        root.addView(startBtn);

        setContentView(scroll);
    }

    private void pickDateTime() {
        Calendar now = Calendar.getInstance();
        new DatePickerDialog(this, (dp, y, m, d) -> {
            new TimePickerDialog(this, (tp, h, min) -> {
                Calendar c = Calendar.getInstance();
                c.set(y, m, d, h, min, 0);
                scheduledAt = c;
                scheduleText.setText("Starts at " + android.text.format.DateFormat.format("dd MMM yyyy, HH:mm", c));
            }, now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE), true).show();
        }, now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH)).show();
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_THUMB && res == RESULT_OK && data != null) {
            thumbUri = data.getData();
            thumbText.setText("Thumbnail selected");
        } else if (req == REQ_OVERLAY) {
            doStartLive();
        }
    }

    private void startLive() {
        String title = titleBox.getText().toString().trim();
        if (title.isEmpty()) { Toast.makeText(this, "Enter a title", Toast.LENGTH_SHORT).show(); return; }
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Allow 'Display over other apps' for the floating controls, then press Start Live again", Toast.LENGTH_LONG).show();
            startActivityForResult(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())), REQ_OVERLAY);
            return;
        }
        doStartLive();
    }

    private void doStartLive() {
        startBtn.setEnabled(false);
        startBtn.setText("Starting...");
        String title = titleBox.getText().toString().trim();
        boolean isVertical = vertical.isChecked();
        String token = prefs.accessToken();
        String isoSchedule = scheduledAt != null
                ? new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).format(
                    new java.util.Date(scheduledAt.getTimeInMillis() - java.util.TimeZone.getDefault().getRawOffset()))
                : null;
        byte[] thumbJpeg = readThumb();

        new Thread(() -> {
            try {
                String accessToken = token;
                try { accessToken = OAuthDeviceFlow.refreshAccessToken(prefs.clientId(), prefs.clientSecret(), prefs.refreshToken()); prefs.setTokens(accessToken, prefs.refreshToken()); }
                catch (Exception ignored) {}

                YouTubeApi.Result r = YouTubeApi.createBroadcast(accessToken, title, isoSchedule, prefs.quality(), isVertical);
                if (thumbJpeg != null) { try { YouTubeApi.setThumbnail(accessToken, r.broadcastId, thumbJpeg); } catch (Exception ignored) {} }
                if (isoSchedule == null) { try { YouTubeApi.transition(accessToken, r.broadcastId, "testing"); } catch (Exception ignored) {} }

                final String fAccess = accessToken;
                runOnUiThread(() -> {
                    Intent svc = new Intent(this, StreamService.class);
                    svc.putExtra("rtmpUrl", r.ingestionAddress + "/" + r.streamName);
                    svc.putExtra("broadcastId", r.broadcastId);
                    svc.putExtra("accessToken", fAccess);
                    svc.putExtra("vertical", isVertical);
                    svc.putExtra("quality", prefs.quality());
                    svc.putExtra("watchUrl", r.watchUrl);
                    startForegroundService(svc);
                    Toast.makeText(this, "Going live: " + r.watchUrl, Toast.LENGTH_LONG).show();
                    finish();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    startBtn.setEnabled(true); startBtn.setText("Start Live");
                    Toast.makeText(this, "Could not start: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private byte[] readThumb() {
        if (thumbUri == null) return null;
        try {
            InputStream is = getContentResolver().openInputStream(thumbUri);
            Bitmap bmp = BitmapFactory.decodeStream(is);
            if (bmp == null) return null;
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            bmp.compress(Bitmap.CompressFormat.JPEG, 90, bos);
            return bos.toByteArray();
        } catch (Exception e) { return null; }
    }
}
