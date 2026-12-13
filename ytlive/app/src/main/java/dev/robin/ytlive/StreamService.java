package dev.robin.ytlive;

import android.app.*;
import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.*;
import androidx.annotation.Nullable;
import com.pedro.rtplibrary.rtmp.RtmpCamera2;
import com.pedro.rtmp.utils.ConnectCheckerRtmp;

/** Foreground service that owns the RTMP encoder (camera + mic, no preview window needed) and the
 *  floating overlay. One stream per session - this does not run a vertical and a horizontal stream
 *  at the same time; pick the orientation before pressing Start Live. */
public class StreamService extends Service implements ConnectCheckerRtmp {
    public static final String ACTION_PAUSE = "dev.robin.ytlive.PAUSE";
    public static final String ACTION_RESUME = "dev.robin.ytlive.RESUME";
    public static final String ACTION_STOP = "dev.robin.ytlive.STOP";
    public static final String ACTION_MIC = "dev.robin.ytlive.MIC";
    private static final String CHANNEL = "ytlive";

    private RtmpCamera2 rtmp;
    private WindowManager wm;
    private View overlay;
    private boolean micOn = true, paused = false;
    private String broadcastId, accessToken, watchUrl;
    private Prefs prefs;

    @Override public void onCreate() {
        super.onCreate();
        prefs = new Prefs(this);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "Live streaming", NotificationManager.IMPORTANCE_LOW);
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(ch);
        }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) { stopEverything(); return START_NOT_STICKY; }
        if (intent != null && ACTION_PAUSE.equals(intent.getAction())) { setPaused(true); return START_STICKY; }
        if (intent != null && ACTION_RESUME.equals(intent.getAction())) { setPaused(false); return START_STICKY; }
        if (intent != null && ACTION_MIC.equals(intent.getAction())) { toggleMic(); return START_STICKY; }

        if (intent != null && intent.hasExtra("rtmpUrl")) {
            String rtmpUrl = intent.getStringExtra("rtmpUrl");
            boolean vertical = intent.getBooleanExtra("vertical", false);
            int quality = intent.getIntExtra("quality", 2);
            broadcastId = intent.getStringExtra("broadcastId");
            accessToken = intent.getStringExtra("accessToken");
            watchUrl = intent.getStringExtra("watchUrl");
            startForeground(1, buildNotification("Going live..."));
            beginStream(rtmpUrl, vertical, quality);
            showOverlay();
        }
        return START_STICKY;
    }

    private void beginStream(String rtmpUrl, boolean vertical, int quality) {
        int[] w = {640, 854, 1280, 1920};
        int[] h = {360, 480, 720, 1080};
        int[] vbitrate = {800_000, 1_200_000, 2_500_000, 4_500_000};
        int width = vertical ? h[quality] : w[quality];
        int height = vertical ? w[quality] : h[quality];
        int audioKbps = prefs.audioBitrateKbps();

        rtmp = new RtmpCamera2(getApplicationContext(), true, this);
        boolean videoOk = rtmp.prepareVideo(width, height, 30, vbitrate[quality], 0);
        boolean audioOk = rtmp.prepareAudio(audioKbps * 1024, 44100, true, false, false);
        if (!videoOk || !audioOk) {
            updateNotification("Could not start the camera/mic encoder");
            return;
        }
        rtmp.startStream(rtmpUrl);
    }

    private void setPaused(boolean p) {
        paused = p;
        if (rtmp == null) return;
        if (p) rtmp.disableAudio(); // can't blank the video frame without dropping the connection in this library version, so "pause" mutes audio and keeps streaming - see chat note
        else if (micOn) rtmp.enableAudio();
        updateOverlayButtons();
    }

    private void toggleMic() {
        micOn = !micOn;
        if (rtmp != null) { if (micOn && !paused) rtmp.enableAudio(); else rtmp.disableAudio(); }
        updateOverlayButtons();
    }

    private void stopEverything() {
        try { if (rtmp != null && rtmp.isStreaming()) rtmp.stopStream(); } catch (Exception ignored) {}
        if (broadcastId != null && accessToken != null) {
            new Thread(() -> { try { YouTubeApi.complete(accessToken, broadcastId); } catch (Exception ignored) {} }).start();
        }
        removeOverlay();
        stopForeground(true);
        stopSelf();
    }

    // ---- ConnectCheckerRtmp ----
    @Override public void onConnectionStartedRtmp(String rtmpUrl) {}
    @Override public void onConnectionSuccessRtmp() { updateNotification("Live: " + watchUrl); }
    @Override public void onConnectionFailedRtmp(String reason) { updateNotification("Connection failed: " + reason); stopEverything(); }
    @Override public void onNewBitrateRtmp(long bitrate) {}
    @Override public void onDisconnectRtmp() { updateNotification("Disconnected"); }
    @Override public void onAuthErrorRtmp() { updateNotification("RTMP auth error"); stopEverything(); }
    @Override public void onAuthSuccessRtmp() {}

    // ---- overlay ----
    private void showOverlay() {
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        float sizeDp = prefs.overlaySizeDp();
        int sizePx = (int) (sizeDp * getResources().getDisplayMetrics().density);
        FrameLayout bubble = new FrameLayout(this);
        bubble.setBackgroundColor(0xFFE53935);
        bubble.setAlpha(prefs.overlayOpacity());
        TextView label = new TextView(this);
        label.setText("LIVE");
        label.setTextColor(0xFFFFFFFF);
        label.setGravity(Gravity.CENTER);
        bubble.addView(label, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        int type = Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(sizePx, sizePx, type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = 20; lp.y = 200;

        bubble.setOnTouchListener(new View.OnTouchListener() {
            float dx, dy; int startX, startY; long downAt;
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        dx = e.getRawX(); dy = e.getRawY(); startX = lp.x; startY = lp.y; downAt = System.currentTimeMillis();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        lp.x = startX + (int) (e.getRawX() - dx);
                        lp.y = startY + (int) (e.getRawY() - dy);
                        wm.updateViewLayout(bubble, lp);
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (System.currentTimeMillis() - downAt < 200) openControls();
                        return true;
                }
                return false;
            }
        });
        overlay = bubble;
        try { wm.addView(bubble, lp); } catch (Exception ignored) {}
    }

    private void updateOverlayButtons() { /* controls dialog re-reads state each time it opens */ }

    private void openControls() {
        AlertDialog.Builder b = new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert);
        b.setTitle("Stream controls");
        String[] items = {
                paused ? "Resume streaming" : "Pause streaming (mutes audio)",
                "Stop streaming",
                micOn ? "Turn microphone OFF" : "Turn microphone ON"
        };
        b.setItems(items, (d, which) -> {
            if (which == 0) setPaused(!paused);
            else if (which == 1) stopEverything();
            else toggleMic();
        });
        b.setNegativeButton("Close", null);
        android.app.AlertDialog dlg = b.create();
        if (dlg.getWindow() != null) dlg.getWindow().setType(Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE);
        dlg.show();
    }

    private void removeOverlay() {
        if (wm != null && overlay != null) { try { wm.removeView(overlay); } catch (Exception ignored) {} }
        overlay = null;
    }

    private Notification buildNotification(String text) {
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        return b.setContentTitle("YT Live").setContentText(text).setOngoing(true).build();
    }

    private void updateNotification(String text) {
        ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).notify(1, buildNotification(text));
    }

    @Override public void onDestroy() { super.onDestroy(); removeOverlay(); }
    @Nullable @Override public IBinder onBind(Intent intent) { return null; }
}
