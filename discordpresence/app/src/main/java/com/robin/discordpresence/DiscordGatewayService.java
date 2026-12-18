package com.robin.discordpresence;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;

/**
 * Keeps a minimal connection open to the Discord Gateway so the account's presence shows the real
 * "Playing &lt;selected app&gt;" card. There is no way around keeping *some* connection open for this -
 * Discord only shows that card while a session is actively reporting it, so it disappears the
 * instant every connection closes. This service is written to be as cheap as possible: one
 * WebSocket, a heartbeat on whatever interval Discord itself assigns (usually ~40s, not something
 * this app controls or speeds up), and nothing else - no polling, no wakelock, no periodic work.
 *
 * This uses the same "self-bot" Gateway IDENTIFY shape that several open-source personal-presence
 * tools use to log in as a normal user account (not a bot token). Using it is against Discord's
 * Terms of Service (automating a user account) and carries a small risk of the account being
 * flagged - that trade-off was already discussed and accepted before this was built.
 */
public class DiscordGatewayService extends Service {
    public static final String EXTRA_APP_NAME = "app_name";
    private static final String CHANNEL_ID = "discord_presence";
    private static final String TAG = "DiscordPresence";
    private static final String GATEWAY_URL = "wss://gateway.discord.gg/?v=10&encoding=json";
    private static volatile boolean running = false;

    private OkHttpClient client;
    private WebSocket webSocket;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable heartbeatRunnable;
    private String appName = "something";
    private int reconnectAttempts = 0;

    public static boolean isRunning() { return running; }

    @Override
    public void onCreate() {
        super.onCreate();
        client = new OkHttpClient.Builder()
                .pingInterval(0, TimeUnit.SECONDS) // Discord's own heartbeat handles liveness, no need for ws-level pings too
                .build();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && intent.hasExtra(EXTRA_APP_NAME)) {
            appName = intent.getStringExtra(EXTRA_APP_NAME);
        }
        startForeground(1, buildNotification("Connecting..."));
        running = true;
        connect();
        return START_STICKY;
    }

    private void connect() {
        String token = TokenStore.getToken(this);
        if (token == null) {
            stopSelf();
            return;
        }

        Request request = new Request.Builder().url(GATEWAY_URL).build();
        webSocket = client.newWebSocket(request, new WebSocketListener() {
            @Override
            public void onMessage(WebSocket ws, String text) {
                handleMessage(ws, text, token);
            }

            @Override
            public void onFailure(WebSocket ws, Throwable t, @Nullable Response response) {
                Log.w(TAG, "Gateway connection failed: " + t.getMessage());
                scheduleReconnect();
            }

            @Override
            public void onClosed(WebSocket ws, int code, String reason) {
                Log.w(TAG, "Gateway closed: " + code + " " + reason);
                scheduleReconnect();
            }
        });
    }

    private void scheduleReconnect() {
        if (!running) return;
        stopHeartbeat();
        reconnectAttempts++;
        long delay = Math.min(30_000L, 2_000L * reconnectAttempts);
        handler.postDelayed(() -> { if (running) connect(); }, delay);
    }

    private void handleMessage(WebSocket ws, String text, String token) {
        try {
            JSONObject msg = new JSONObject(text);
            int op = msg.getInt("op");
            switch (op) {
                case 10: { // Hello
                    long interval = msg.getJSONObject("d").getLong("heartbeat_interval");
                    startHeartbeat(ws, interval);
                    identify(ws, token);
                    break;
                }
                case 0: { // Dispatch
                    String t = msg.optString("t", "");
                    if ("READY".equals(t)) {
                        reconnectAttempts = 0;
                        handler.post(() -> updateNotification("Playing " + appName));
                    }
                    break;
                }
                case 9: // Invalid session
                    scheduleReconnect();
                    break;
                case 7: // Server asked us to reconnect
                    ws.close(1000, "reconnect");
                    break;
            }
        } catch (Exception e) {
            Log.w(TAG, "Bad gateway frame: " + e.getMessage());
        }
    }

    private void identify(WebSocket ws, String token) {
        try {
            JSONObject properties = new JSONObject()
                    .put("os", "android")
                    .put("browser", "discord_presence")
                    .put("device", "discord_presence");

            JSONObject activity = new JSONObject()
                    .put("name", appName)
                    .put("type", 0); // 0 = "Playing"

            JSONObject presence = new JSONObject()
                    .put("since", JSONObject.NULL)
                    .put("activities", new JSONArray().put(activity))
                    .put("status", "online")
                    .put("afk", false);

            JSONObject d = new JSONObject()
                    .put("token", token)
                    .put("properties", properties)
                    .put("presence", presence)
                    .put("compress", false);

            JSONObject identify = new JSONObject().put("op", 2).put("d", d);
            ws.send(identify.toString());
        } catch (Exception e) {
            Log.e(TAG, "Identify build failed", e);
        }
    }

    private void startHeartbeat(WebSocket ws, long intervalMs) {
        stopHeartbeat();
        heartbeatRunnable = new Runnable() {
            @Override
            public void run() {
                try {
                    JSONObject beat = new JSONObject().put("op", 1).put("d", JSONObject.NULL);
                    ws.send(beat.toString());
                } catch (Exception ignored) { }
                handler.postDelayed(this, intervalMs);
            }
        };
        handler.postDelayed(heartbeatRunnable, intervalMs);
    }

    private void stopHeartbeat() {
        if (heartbeatRunnable != null) handler.removeCallbacks(heartbeatRunnable);
        heartbeatRunnable = null;
    }

    /** Change what's shown without tearing the connection down (not currently wired to any UI button, but available). */
    public void updatePresence(String newAppName) {
        this.appName = newAppName;
        if (webSocket == null) return;
        try {
            JSONObject activity = new JSONObject().put("name", newAppName).put("type", 0);
            JSONObject d = new JSONObject()
                    .put("since", JSONObject.NULL)
                    .put("activities", new JSONArray().put(activity))
                    .put("status", "online")
                    .put("afk", false);
            webSocket.send(new JSONObject().put("op", 3).put("d", d).toString());
            updateNotification("Playing " + newAppName);
        } catch (Exception e) {
            Log.e(TAG, "Presence update failed", e);
        }
    }

    private Notification buildNotification(String text) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm != null) {
            NotificationChannel channel = nm.getNotificationChannel(CHANNEL_ID);
            if (channel == null) {
                channel = new NotificationChannel(CHANNEL_ID, "Discord Presence", NotificationManager.IMPORTANCE_MIN);
                channel.setShowBadge(false);
                nm.createNotificationChannel(channel);
            }
        }
        Intent openIntent = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, openIntent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Discord Presence")
                .setContentText(text)
                .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setPriority(NotificationCompat.PRIORITY_MIN)
                .setOngoing(true)
                .setContentIntent(pi)
                .build();
    }

    private void updateNotification(String text) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null) nm.notify(1, buildNotification(text));
    }

    @Override
    public void onDestroy() {
        running = false;
        stopHeartbeat();
        if (webSocket != null) webSocket.close(1000, "stopped");
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) { return null; }
}
