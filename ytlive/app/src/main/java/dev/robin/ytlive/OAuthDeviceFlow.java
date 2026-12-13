package dev.robin.ytlive;

import android.os.Handler;
import android.os.Looper;
import org.json.JSONObject;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Google OAuth 2.0 "Device authorization grant" - no app secret embedded in the APK at build time,
 *  the user pastes their OWN Google Cloud OAuth client id/secret once in Settings (see Prefs). */
public class OAuthDeviceFlow {
    public interface Callback {
        void onCode(String userCode, String verificationUrl);
        void onSuccess(String accessToken, String refreshToken);
        void onError(String message);
    }

    private static final String SCOPE = "https://www.googleapis.com/auth/youtube https://www.googleapis.com/auth/youtube.upload";
    private final Handler main = new Handler(Looper.getMainLooper());
    private volatile boolean cancelled = false;

    public void cancel() { cancelled = true; }

    public void start(String clientId, String clientSecret, Callback cb) {
        new Thread(() -> {
            try {
                JSONObject code = post("https://oauth2.googleapis.com/device/code",
                        "client_id=" + enc(clientId) + "&scope=" + enc(SCOPE));
                String deviceCode = code.getString("device_code");
                String userCode = code.getString("user_code");
                String verUrl = code.optString("verification_url", code.optString("verification_uri", "https://www.google.com/device"));
                int interval = Math.max(5, code.optInt("interval", 5));
                int expiresIn = code.optInt("expires_in", 1800);
                main.post(() -> cb.onCode(userCode, verUrl));

                long deadline = System.currentTimeMillis() + expiresIn * 1000L;
                while (!cancelled && System.currentTimeMillis() < deadline) {
                    Thread.sleep(interval * 1000L);
                    if (cancelled) return;
                    try {
                        JSONObject tok = post("https://oauth2.googleapis.com/token",
                                "client_id=" + enc(clientId) + "&client_secret=" + enc(clientSecret)
                                        + "&device_code=" + enc(deviceCode) + "&grant_type=" + enc("urn:ietf:params:oauth:grant-type:device_code"));
                        String access = tok.getString("access_token");
                        String refresh = tok.optString("refresh_token", "");
                        main.post(() -> cb.onSuccess(access, refresh));
                        return;
                    } catch (ApiError e) {
                        if ("authorization_pending".equals(e.code) || "slow_down".equals(e.code)) continue;
                        main.post(() -> cb.onError(e.getMessage()));
                        return;
                    }
                }
                if (!cancelled) main.post(() -> cb.onError("Timed out waiting for you to approve the code"));
            } catch (Exception e) {
                main.post(() -> cb.onError(String.valueOf(e.getMessage())));
            }
        }).start();
    }

    /** Exchanges a refresh token for a new access token (call off the main thread). */
    public static String refreshAccessToken(String clientId, String clientSecret, String refreshToken) throws Exception {
        JSONObject tok = post("https://oauth2.googleapis.com/token",
                "client_id=" + enc(clientId) + "&client_secret=" + enc(clientSecret)
                        + "&refresh_token=" + enc(refreshToken) + "&grant_type=refresh_token");
        return tok.getString("access_token");
    }

    private static class ApiError extends Exception {
        final String code;
        ApiError(String code, String msg) { super(msg); this.code = code; }
    }

    private static JSONObject post(String url, String body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setConnectTimeout(20000); c.setReadTimeout(20000);
        c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
        c.getOutputStream().write(body.getBytes(StandardCharsets.UTF_8));
        int code = c.getResponseCode();
        InputStream is = code >= 400 ? c.getErrorStream() : c.getInputStream();
        String resp = readAll(is);
        JSONObject j = new JSONObject(resp);
        if (code >= 400) throw new ApiError(j.optString("error", "error"), j.optString("error_description", resp));
        return j;
    }

    private static String readAll(InputStream is) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096]; int n;
        while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
        return bos.toString("UTF-8");
    }

    private static String enc(String s) {
        try { return java.net.URLEncoder.encode(s, "UTF-8"); } catch (Exception e) { return s; }
    }
}
