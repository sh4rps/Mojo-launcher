package dev.robin.ytlive;

import android.content.Context;
import android.content.SharedPreferences;

public class Prefs {
    private final SharedPreferences sp;
    public Prefs(Context c) { sp = c.getSharedPreferences("ytlive", Context.MODE_PRIVATE); }

    public String clientId() { return sp.getString("clientId", ""); }
    public String clientSecret() { return sp.getString("clientSecret", ""); }
    public void setCreds(String id, String secret) { sp.edit().putString("clientId", id).putString("clientSecret", secret).apply(); }

    public String accessToken() { return sp.getString("accessToken", null); }
    public String refreshToken() { return sp.getString("refreshToken", null); }
    public void setTokens(String access, String refresh) { sp.edit().putString("accessToken", access).putString("refreshToken", refresh).apply(); }
    public void clearTokens() { sp.edit().remove("accessToken").remove("refreshToken").apply(); }

    public String channelTitle() { return sp.getString("channelTitle", ""); }
    public void setChannelTitle(String t) { sp.edit().putString("channelTitle", t).apply(); }

    public int quality() { return sp.getInt("quality", 2); } // 0=360p 1=480p 2=720p 3=1080p
    public void setQuality(int q) { sp.edit().putInt("quality", q).apply(); }

    public int audioBitrateKbps() { return sp.getInt("audioKbps", 128); }
    public void setAudioBitrateKbps(int v) { sp.edit().putInt("audioKbps", v).apply(); }

    public float overlayOpacity() { return sp.getFloat("overlayOpacity", 0.9f); }
    public void setOverlayOpacity(float v) { sp.edit().putFloat("overlayOpacity", v).apply(); }

    public float overlaySizeDp() { return sp.getFloat("overlaySize", 64f); }
    public void setOverlaySizeDp(float v) { sp.edit().putFloat("overlaySize", v).apply(); }
}
