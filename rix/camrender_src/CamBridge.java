package aerix.client.mod.cam;

import java.io.File;
import java.io.FileInputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Properties;

/**
 * 1st Person Camera Render, launcher level.
 *
 * This class ships inside the launcher's own bundled client bridge (aerix_client.jar), which
 * RixLauncher2 copies into every managed Fabric/Quilt instance right before launch. The Renderer
 * tab switch and the in-game Quick Settings switch write config/rix_camera_render.properties;
 * this class polls that file and, while the switch is ON and the camera is in first person or in
 * the front ("2nd person") view, rejects every box that is completely behind the camera plane.
 * The normal third-person view is left exactly as it is.
 *
 * Only Fabric intermediary names that are identical from Minecraft 1.16.5 to 1.21.11 are used
 * (checked against Yarn mappings), so the same launcher build works for every version in that
 * range. Every lookup is guarded: any failure simply leaves normal rendering untouched.
 */
public final class CamBridge {
    private static final String LIVE_FILE = "config/rix_camera_render.properties";
    private static volatile boolean enabled;
    private static long stamp = Long.MIN_VALUE;
    private static long lastPoll;

    private static volatile boolean ready;
    private static volatile Object mc;
    private static Method mGetPerspective, mGetCamera, mGetYaw, mGetPitch;
    private static Field fOptions, fGameRenderer, fRunDir;

    private static Class<?> frustumClass;
    private static Field fFrustumX, fFrustumY, fFrustumZ;
    private static Class<?> boxClass;
    private static Field fBoxMinX, fBoxMinY, fBoxMinZ, fBoxMaxX, fBoxMaxY, fBoxMaxZ;

    private static Object camera;
    private static Object cameraOwner;
    private static Object lastPerspective;
    private static Method mIsFirstPerson, mIsFrontView;
    private static float lastYaw = Float.NaN, lastPitch = Float.NaN;
    private static double fx, fy, fz;

    private static long activeCheckAt;
    private static boolean activeCached;

    private CamBridge() { }

    /** True when the whole box is behind the camera plane, so nothing in it can be on screen. */
    public static boolean behind(Object frustum, Object box) {
        try {
            if (frustum == null || box == null) return false;
            if (!isEnabledLive()) return false;
            if (!isActive()) return false;
            if (!ensureFrustum(frustum) || !ensureBox(box)) return false;
            if (!refreshForward()) return false;
            double cx = fFrustumX.getDouble(frustum);
            double cy = fFrustumY.getDouble(frustum);
            double cz = fFrustumZ.getDouble(frustum);
            double minX = fBoxMinX.getDouble(box);
            double minY = fBoxMinY.getDouble(box);
            double minZ = fBoxMinZ.getDouble(box);
            double maxX = fBoxMaxX.getDouble(box);
            double maxY = fBoxMaxY.getDouble(box);
            double maxZ = fBoxMaxZ.getDouble(box);
            double nearest = -Double.MAX_VALUE;
            for (int i = 0; i < 8; i++) {
                double x = (i & 1) == 0 ? minX : maxX;
                double y = (i & 2) == 0 ? minY : maxY;
                double z = (i & 4) == 0 ? minZ : maxZ;
                double d = (x - cx) * fx + (y - cy) * fy + (z - cz) * fz;
                if (d > nearest) nearest = d;
            }
            return nearest < -0.25;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean ensureReady() {
        if (ready) return true;
        synchronized (CamBridge.class) {
            if (ready) return true;
            try {
                Method getInstance = null;
                try {
                    Class<?> cls = Class.forName("net.minecraft.class_310", false,
                            CamBridge.class.getClassLoader());
                    getInstance = findMethod(cls, "method_1551", "getInstance");
                } catch (Throwable ignored) {
                }
                if (getInstance == null) {
                    Class<?> cls = Class.forName("net.minecraft.client.Minecraft", false,
                            CamBridge.class.getClassLoader());
                    getInstance = findMethod(cls, "getInstance");
                }
                if (getInstance == null) return false;
                Object client = invoke(getInstance, null);
                if (client == null) return false;
                Class<?> c = client.getClass();
                Field optionsField = findField(c, "field_1690", "options");
                Field rendererField = findField(c, "field_1773", "gameRenderer");
                if (optionsField == null || rendererField == null) return false;
                Object options = optionsField.get(client);
                if (options == null) return false;
                Method getPerspective = findMethod(options.getClass(), "method_31044", "getPerspective");
                if (getPerspective == null) return false;
                fOptions = optionsField;
                fGameRenderer = rendererField;
                fRunDir = findField(c, "field_1697", "runDirectory", "gameDirectory");
                mGetPerspective = getPerspective;
                mc = client;
                ready = true;
                return true;
            } catch (Throwable ignored) {
                return false;
            }
        }
    }

    private static boolean isActive() {
        long now = System.currentTimeMillis();
        if (now - activeCheckAt < 40L) return activeCached;
        activeCheckAt = now;
        boolean result = false;
        try {
            if (ensureReady()) {
                Object client = mc;
                Object options = fOptions.get(client);
                if (options != null) {
                    Object perspective = invoke(mGetPerspective, options);
                    if (perspective != null) {
                        if (perspective != lastPerspective || mIsFirstPerson == null || mIsFrontView == null) {
                            lastPerspective = perspective;
                            mIsFirstPerson = findMethod(perspective.getClass(), "method_31034", "isFirstPerson");
                            mIsFrontView = findMethod(perspective.getClass(), "method_31035", "isFrontView");
                        }
                        if (mIsFirstPerson != null && Boolean.TRUE.equals(invoke(mIsFirstPerson, perspective))) {
                            result = true;
                        } else if (mIsFrontView != null && Boolean.TRUE.equals(invoke(mIsFrontView, perspective))) {
                            result = true;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        activeCached = result;
        return result;
    }

    private static boolean refreshForward() {
        try {
            if (!ensureReady()) return false;
            Object renderer = fGameRenderer.get(mc);
            if (renderer == null) return false;
            if (camera == null || cameraOwner != renderer) {
                if (mGetCamera == null) {
                    mGetCamera = findMethod(renderer.getClass(), "method_19418", "getCamera");
                }
                if (mGetCamera == null) return false;
                camera = invoke(mGetCamera, renderer);
                cameraOwner = renderer;
                mGetYaw = null;
                mGetPitch = null;
                lastYaw = Float.NaN;
                lastPitch = Float.NaN;
            }
            if (camera == null) return false;
            if (mGetYaw == null) mGetYaw = findMethod(camera.getClass(), "method_19330", "getYaw");
            if (mGetPitch == null) mGetPitch = findMethod(camera.getClass(), "method_19329", "getPitch");
            if (mGetYaw == null || mGetPitch == null) return false;
            Object yawObj = invoke(mGetYaw, camera);
            Object pitchObj = invoke(mGetPitch, camera);
            if (!(yawObj instanceof Number) || !(pitchObj instanceof Number)) return false;
            float yaw = ((Number) yawObj).floatValue();
            float pitch = ((Number) pitchObj).floatValue();
            if (yaw != lastYaw || pitch != lastPitch) {
                double yawRad = Math.toRadians(yaw);
                double pitchRad = Math.toRadians(pitch);
                double cosPitch = Math.cos(pitchRad);
                fx = -Math.sin(yawRad) * cosPitch;
                fy = -Math.sin(pitchRad);
                fz = Math.cos(yawRad) * cosPitch;
                lastYaw = yaw;
                lastPitch = pitch;
            }
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean isEnabledLive() {
        long now = System.currentTimeMillis();
        if (now - lastPoll < 250L) return enabled;
        lastPoll = now;
        try {
            if (!ensureReady()) return false;
            File dir = new File(".");
            if (fRunDir != null) {
                Object d = fRunDir.get(mc);
                if (d instanceof File) dir = (File) d;
            }
            File file = new File(dir, LIVE_FILE);
            long t = file.isFile() ? file.lastModified() : -1L;
            if (t != stamp) {
                stamp = t;
                boolean v = false;
                if (t >= 0) {
                    Properties p = new Properties();
                    FileInputStream in = new FileInputStream(file);
                    try {
                        p.load(in);
                    } finally {
                        in.close();
                    }
                    v = Boolean.parseBoolean(p.getProperty("enabled", "false").trim());
                }
                enabled = v;
            }
        } catch (Throwable ignored) {
        }
        return enabled;
    }

    private static boolean ensureFrustum(Object frustum) throws Exception {
        Class<?> c = frustum.getClass();
        if (c != frustumClass) {
            Field x = findField(c, "field_20995", "x");
            Field y = findField(c, "field_20996", "y");
            Field z = findField(c, "field_20997", "z");
            if (x == null || y == null || z == null) return false;
            fFrustumX = x;
            fFrustumY = y;
            fFrustumZ = z;
            frustumClass = c;
        }
        return fFrustumX != null;
    }

    private static boolean ensureBox(Object box) throws Exception {
        Class<?> c = box.getClass();
        if (c != boxClass) {
            Field minX = findField(c, "field_1323", "minX");
            Field minY = findField(c, "field_1322", "minY");
            Field minZ = findField(c, "field_1321", "minZ");
            Field maxX = findField(c, "field_1320", "maxX");
            Field maxY = findField(c, "field_1325", "maxY");
            Field maxZ = findField(c, "field_1324", "maxZ");
            if (minX == null || minY == null || minZ == null
                    || maxX == null || maxY == null || maxZ == null) return false;
            fBoxMinX = minX;
            fBoxMinY = minY;
            fBoxMinZ = minZ;
            fBoxMaxX = maxX;
            fBoxMaxY = maxY;
            fBoxMaxZ = maxZ;
            boxClass = c;
        }
        return fBoxMinX != null;
    }

    private static Object invoke(Method m, Object target) {
        try {
            return m.invoke(target);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Field findField(Class<?> cls, String... names) {
        for (Class<?> c = cls; c != null && c != Object.class; c = c.getSuperclass()) {
            for (int i = 0; i < names.length; i++) {
                try {
                    Field f = c.getDeclaredField(names[i]);
                    f.setAccessible(true);
                    return f;
                } catch (NoSuchFieldException ignored) {
                }
            }
        }
        return null;
    }

    private static Method findMethod(Class<?> cls, String... names) {
        for (Class<?> c = cls; c != null; c = c.getSuperclass()) {
            for (int i = 0; i < names.length; i++) {
                try {
                    Method m = c.getDeclaredMethod(names[i]);
                    if (m.getParameterTypes().length != 0) continue;
                    m.setAccessible(true);
                    return m;
                } catch (NoSuchMethodException ignored) {
                }
            }
        }
        return null;
    }
}
