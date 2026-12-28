package net.kdt.pojavlaunch.game;

import android.content.Context;
import android.content.SharedPreferences;

import net.kdt.pojavlaunch.instances.Instance;
import net.kdt.pojavlaunch.instances.Instances;
import net.kdt.pojavlaunch.prefs.LauncherPreferences;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;

/**
 * 1st Person Camera Render switch, launcher level.
 *
 * The launcher bundles the culling hook in its own client bridge (aerix_client.jar, copied into
 * every managed Fabric/Quilt instance automatically), so it works across Minecraft versions
 * without downloading a version-specific mod. This bridge saves the switch and writes
 * config/rix_camera_render.properties into the active/selected instance so the hook picks the
 * change up live, also in the middle of a running game.
 */
public final class RixCameraRender {
    public static final String PREF_KEY = "rix_camrender_enabled";
    private static final String LIVE_FILE = "rix_camera_render.properties";
    private static volatile File activeGameDir;

    private RixCameraRender() {}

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

    /** Saves the switch and writes the live config for the running game and the selected instance. */
    public static void save(Context context, boolean enabled) {
        try {
            prefs(context).edit().putBoolean(PREF_KEY, enabled).apply();
        } catch (Throwable ignored) {}
        File active = activeGameDir;
        if (active != null) writeTo(active, enabled);
        try {
            Instance inst = Instances.loadSelectedInstance();
            if (inst != null) {
                File dir = inst.getGameDirectory();
                if (dir != null && (active == null || !dir.getAbsolutePath().equals(active.getAbsolutePath())))
                    writeTo(dir, enabled);
            }
        } catch (Throwable ignored) {}
    }

    /** Called when the game starts: remembers the game dir and applies the saved switch. */
    public static void applySaved(Context context, File gameDir) {
        if (gameDir != null) activeGameDir = gameDir;
        boolean enabled = isEnabled(context);
        if (gameDir != null) writeTo(gameDir, enabled);
    }

    private static void writeTo(File dir, boolean enabled) {
        try {
            File cfg = new File(dir, "config");
            if (!cfg.exists() && !cfg.mkdirs()) return;
            File out = new File(cfg, LIVE_FILE);
            try (Writer w = new OutputStreamWriter(new FileOutputStream(out), StandardCharsets.UTF_8)) {
                w.write("# Rix 1st Person Camera Render (launcher camera hook)\n");
                w.write("enabled=" + (enabled ? "true" : "false") + "\n");
                w.write("time=" + System.currentTimeMillis() + "\n");
            }
        } catch (Throwable ignored) {}
    }
}
