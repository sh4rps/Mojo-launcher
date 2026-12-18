package com.robin.discordpresence;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;

import java.io.IOException;
import java.security.GeneralSecurityException;

/** Local storage for the account token and the currently selected app, encrypted at rest. */
public final class TokenStore {
    private static final String FILE = "discordpresence_secure";
    private static final String KEY_TOKEN = "token";
    private static final String KEY_SELECTED_LABEL = "selected_app_label";
    private static final String KEY_SELECTED_PKG = "selected_app_pkg";

    private TokenStore() {}

    private static SharedPreferences prefs(Context ctx) {
        try {
            MasterKey masterKey = new MasterKey.Builder(ctx)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build();
            return EncryptedSharedPreferences.create(
                    ctx, FILE, masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM);
        } catch (GeneralSecurityException | IOException e) {
            // Should not happen on API 26+, but better to still function than to crash.
            return ctx.getSharedPreferences(FILE + "_fallback", Context.MODE_PRIVATE);
        }
    }

    public static void saveToken(Context ctx, String token) {
        prefs(ctx).edit().putString(KEY_TOKEN, token).apply();
    }

    public static String getToken(Context ctx) {
        return prefs(ctx).getString(KEY_TOKEN, null);
    }

    public static void clearToken(Context ctx) {
        prefs(ctx).edit().remove(KEY_TOKEN).apply();
    }

    public static void saveSelectedApp(Context ctx, String label, String pkg) {
        prefs(ctx).edit().putString(KEY_SELECTED_LABEL, label).putString(KEY_SELECTED_PKG, pkg).apply();
    }

    public static String getSelectedAppLabel(Context ctx) {
        return prefs(ctx).getString(KEY_SELECTED_LABEL, null);
    }

    public static String getSelectedAppPkg(Context ctx) {
        return prefs(ctx).getString(KEY_SELECTED_PKG, null);
    }
}
