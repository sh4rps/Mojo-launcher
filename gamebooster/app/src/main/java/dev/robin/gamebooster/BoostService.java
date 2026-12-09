package dev.robin.gamebooster;

import android.app.*;
import android.content.*;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.provider.Settings;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/** Runs the chosen boost mode for a game session: clean background apps, hold a wake lock, show the "activated" badge. */
public class BoostService extends Service {
    static final String EXTRA_PKG = "pkg", EXTRA_MODE = "mode", ACTION_STOP = "stop";
    private final Handler h = new Handler(Looper.getMainLooper());
    private PowerManager.WakeLock wl;
    private TextView badge;
    private String game; private int mode;
    private int cleaned;
    private NotificationManager nm;

    @Override public int onStartCommand(Intent i, int f, int id) {
        if (i == null || ACTION_STOP.equals(i.getAction())) { stopSelf(); return START_NOT_STICKY; }
        game = i.getStringExtra(EXTRA_PKG); mode = i.getIntExtra(EXTRA_MODE, 1);
        nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("boost", "Game boost", NotificationManager.IMPORTANCE_LOW));
        PendingIntent stop = PendingIntent.getService(this, 1, new Intent(this, BoostService.class).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, "boost").setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle("Game Booster: " + MainActivity.MODES[mode]).setContentText("Tap Stop to end the boost")
                .addAction(new Notification.Action.Builder(null, "Stop", stop).build()).setOngoing(true).build();
        try { startForeground(11, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE); } catch (Throwable t) { startForeground(11, n); }

        clean();
        if (mode >= 1) {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "gamebooster:session");
            wl.acquire(3 * 60 * 60 * 1000L);
            if (nm.isNotificationPolicyAccessGranted()) {
                try { nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY); } catch (Throwable ignored) { }
            }
        }
        if (mode == 2) h.postDelayed(loop, 30000);
        showBadge();
        return START_NOT_STICKY;
    }

    private final Runnable loop = new Runnable() { @Override public void run() { clean(); h.postDelayed(this, 30000); } };

    /** Ends background processes of ordinary apps. Android decides what actually dies; the game itself, the launcher, keyboard and phone are never touched. */
    private void clean() {
        try {
            ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
            PackageManager pm = getPackageManager();
            Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            String launcher = null;
            android.content.pm.ResolveInfo r = pm.resolveActivity(home, 0);
            if (r != null) launcher = r.activityInfo.packageName;
            String ime = Settings.Secure.getString(getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
            List<ApplicationInfo> apps = pm.getInstalledApplications(0);
            int n = 0;
            for (ApplicationInfo a : apps) {
                if ((a.flags & ApplicationInfo.FLAG_SYSTEM) != 0 && (a.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0) continue;
                String p = a.packageName;
                if (p.equals(game) || p.equals(getPackageName()) || p.equals(launcher)) continue;
                if (ime != null && ime.startsWith(p + "/")) continue;
                if (p.contains("dialer") || p.contains("telecom") || p.contains("phone")) continue;
                am.killBackgroundProcesses(p); n++;
            }
            cleaned = n;
        } catch (Throwable ignored) { }
    }

    private void showBadge() {
        String text = "⚡ Game Booster activated · " + MainActivity.MODES[mode];
        if (!Settings.canDrawOverlays(this)) { Toast.makeText(this, text, Toast.LENGTH_LONG).show(); return; }
        try {
            WindowManager wm = (WindowManager) getSystemService(WINDOW_SERVICE);
            badge = new TextView(this);
            badge.setText(text); badge.setTextColor(Color.WHITE); badge.setTextSize(13);
            badge.setPadding(36, 18, 36, 18);
            GradientDrawable bg = new GradientDrawable(); bg.setColor(0xE6101820); bg.setCornerRadius(60); bg.setStroke(2, 0xFF00E5A0);
            badge.setBackground(bg);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.START; lp.x = 24; lp.y = 24;
            wm.addView(badge, lp);
            badge.setAlpha(0f); badge.animate().alpha(1f).setDuration(250).start();
            h.postDelayed(() -> { if (badge != null) badge.animate().alpha(0f).setDuration(400).withEndAction(this::removeBadge).start(); }, 3200);
        } catch (Throwable t) { Toast.makeText(this, text, Toast.LENGTH_LONG).show(); }
    }

    private void removeBadge() {
        try { if (badge != null) ((WindowManager) getSystemService(WINDOW_SERVICE)).removeView(badge); } catch (Throwable ignored) { }
        badge = null;
    }

    @Override public void onDestroy() {
        h.removeCallbacksAndMessages(null);
        removeBadge();
        if (wl != null && wl.isHeld()) wl.release();
        try { if (mode >= 1 && nm != null && nm.isNotificationPolicyAccessGranted()) nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL); } catch (Throwable ignored) { }
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent i) { return null; }
}
