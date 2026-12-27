package net.kdt.pojavlaunch.game;

import android.content.Context;
import android.content.SharedPreferences;

import net.kdt.pojavlaunch.prefs.LauncherPreferences;

/**
 * DLSS 5 Frame Generation (2x) switch.
 *
 * The effect itself runs in libaerix_framegen.so (linked into the bundled libglfw.so, i.e. the
 * game's swap hook) and inserts one motion-tracked in-between frame between real frames. The
 * game runs in the launcher's process, so toggling this from the Render tab or from the in-game
 * quick settings takes effect immediately, also in the middle of a running game.
 */
public final class RixFrameGen {
    public static final String PREF_KEY = "rix_framegen_enabled";
    /** Must match RIX_FG_STATUS_* in framegen.h. */
    public static final int STATUS_OFF = 0;
    public static final int STATUS_OK = 1;
    public static final int STATUS_UNSUPPORTED = 2;
    public static final int STATUS_ERROR = 3;

    private static final boolean AVAILABLE;
    static {
        boolean loaded;
        try {
            System.loadLibrary("aerix_framegen");
            loaded = true;
        } catch (Throwable t) {
            loaded = false;
        }
        AVAILABLE = loaded;
    }

    private RixFrameGen() {}

    private static SharedPreferences prefs(Context context) {
        SharedPreferences prefs = LauncherPreferences.DEFAULT_PREF;
        if (prefs != null) return prefs;
        return context.getSharedPreferences("launcherpreferences", Context.MODE_PRIVATE);
    }

    public static boolean isEnabled(Context context) {
        try {
            return prefs(context).getBoolean(PREF_KEY, false);
        } catch (Throwable t) {
            return false;
        }
    }

    /** Saves the switch and applies it to the running game at once. */
    public static void save(Context context, boolean enabled) {
        try {
            prefs(context).edit().putBoolean(PREF_KEY, enabled).apply();
        } catch (Throwable ignored) { }
        updateRefreshRate(context);
        setEnabled(enabled);
    }

    public static void setEnabled(boolean enabled) {
        if (!AVAILABLE) return;
        try {
            nativeSetEnabled(enabled);
        } catch (Throwable ignored) { }
    }

    /** Applies the saved choice; called by the game activity before the game starts rendering. */
    public static void applySaved(Context context) {
        updateRefreshRate(context);
        setEnabled(isEnabled(context));
    }

    /**
     * Tells the engine the display refresh rate. The engine generates no extra frames when the
     * game already runs close to this rate, so high-FPS games do not lose real FPS.
     */
    private static void updateRefreshRate(Context context) {
        if (!AVAILABLE || context == null) return;
        try {
            android.view.Display display = context.getDisplay();
            if (display == null) {
                android.view.WindowManager wm =
                        (android.view.WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
                if (wm != null) display = wm.getDefaultDisplay();
            }
            if (display != null) nativeSetRefreshRate(display.getRefreshRate());
        } catch (Throwable ignored) { }
    }

    public static boolean isAvailable() {
        return AVAILABLE;
    }

    public static int status() {
        if (!AVAILABLE) return STATUS_OFF;
        try {
            return nativeStatus();
        } catch (Throwable t) {
            return STATUS_OFF;
        }
    }

    public static long generatedFrames() {
        if (!AVAILABLE) return -1L;
        try {
            return nativeGeneratedFrames();
        } catch (Throwable t) {
            return -1L;
        }
    }

    private static native void nativeSetEnabled(boolean enabled);
    private static native void nativeSetRefreshRate(float hz);
    private static native int nativeStatus();
    private static native long nativeGeneratedFrames();
}
