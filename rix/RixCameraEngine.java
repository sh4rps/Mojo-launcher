package net.kdt.pojavlaunch.game;

import android.content.Context;

import net.kdt.pojavlaunch.Tools;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/** Installs the launcher's camera-culling Java agent (engine, not a mod). */
public final class RixCameraEngine {
    public static final String ASSET_DIR = "components/rix_camera_engine";
    public static final String ASSET_JAR = "rix_camera_engine.jar";
    public static final String INSTALLED_NAME = "rix_camera_engine.jar";

    private RixCameraEngine() {}

    /** Copies the bundled agent jar into the data dir and returns its file (or null). */
    public static File install(Context context) {
        if (context == null) return null;
        try {
            File dir = new File(Tools.DIR_DATA, "rix_camera_engine");
            if (!dir.exists() && !dir.mkdirs()) return null;
            File target = new File(dir, INSTALLED_NAME);
            // Only copy if missing or empty; agent jar rarely changes between builds.
            if (target.isFile() && target.length() > 1024L) return target;
            try (InputStream in = context.getAssets().open(ASSET_DIR + "/" + ASSET_JAR);
                 OutputStream out = new FileOutputStream(target)) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            }
            if (target.isFile() && target.length() > 1024L) return target;
            return null;
        } catch (Throwable t) {
            return null;
        }
    }
}
