package aerix.engine.cam;

import java.io.File;
import java.io.FileInputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Properties;

/** Launcher-level 1st Person Camera Render engine. Ships as a Java agent (not a mod). */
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
    private static Object INSTR;

    private CamBridge() { }

    public static void setInstrumentation(Object inst) { INSTR = inst; }

    private static ClassLoader cl(Object o) {
        if (o != null) {
            ClassLoader c = o.getClass().getClassLoader();
            if (c != null) return c;
        }
        ClassLoader c = Thread.currentThread().getContextClassLoader();
        if (c != null) return c;
        return CamBridge.class.getClassLoader();
    }

    public static boolean behind(Object frustum, Object box) {
        try {
            if (frustum == null || box == null) return false;
            if (!isEnabledLive(frustum)) return false;
            if (!isActive(frustum)) return false;
            if (!ensureFrustum(frustum) || !ensureBox(box)) return false;
            if (!refreshForward(frustum)) return false;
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

    private static boolean ensureReady(Object ref) {
        if (ready) return true;
        synchronized (CamBridge.class) {
            if (ready) return true;
            try {
                ClassLoader loader = cl(ref);
                Method getInstance = null;
                try {
                    Class<?> cls = Class.forName("net.minecraft.class_310", false, loader);
                    getInstance = findMethod(cls, "method_1551", "getInstance");
                } catch (Throwable ignored) { }
                if (getInstance == null) {
                    try {
                        Class<?> cls = Class.forName("net.minecraft.client.Minecraft", false, loader);
                        getInstance = findMethod(cls, "getInstance");
                    } catch (Throwable ignored) { }
                }
                if (getInstance != null) {
                    Object client = invoke(getInstance, null);
                    if (client != null && bindClient(client)) return true;
                }
            } catch (Throwable ignored) { }
            tryObfuscated();
            return ready;
        }
    }

    private static boolean bindClient(Object client) {
        try {
            Class<?> c = client.getClass();
            Field optionsField = findField(c, "field_1690", "options");
            Field rendererField = findField(c, "field_1773", "gameRenderer");
            if (optionsField == null || rendererField == null) {
                for (Field f : c.getDeclaredFields()) {
                    if ((f.getModifiers() & Modifier.STATIC) != 0) continue;
                    f.setAccessible(true);
                    Class<?> t = f.getType();
                    if (optionsField == null && hasPerspectiveType(t)) optionsField = f;
                    if (rendererField == null && hasCameraType(t)) rendererField = f;
                }
            }
            if (optionsField == null || rendererField == null) return false;
            Object options = optionsField.get(client);
            if (options == null) return false;
            Method getPerspective = findPerspectiveMethod(options.getClass());
            if (getPerspective == null) return false;
            fOptions = optionsField;
            fGameRenderer = rendererField;
            fRunDir = findField(c, "field_1697", "runDirectory", "gameDirectory");
            if (fRunDir == null) {
                for (Field f : c.getDeclaredFields()) {
                    if ((f.getModifiers() & Modifier.STATIC) != 0) continue;
                    if (f.getType() == File.class) { f.setAccessible(true); fRunDir = f; break; }
                }
            }
            mGetPerspective = getPerspective;
            mc = client;
            ready = true;
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void tryObfuscated() {
        if (INSTR == null) return;
        try {
            Object[] loaded = null;
            try {
                Method m = INSTR.getClass().getMethod("getAllLoadedClasses");
                loaded = (Object[]) m.invoke(INSTR);
            } catch (Throwable ignored) { }
            if (loaded == null) return;
            for (Object o : loaded) {
                if (!(o instanceof Class)) continue;
                Class<?> cls = (Class<?>) o;
                Method getInstance = null;
                Field instanceField = null;
                for (Method m : cls.getDeclaredMethods()) {
                    if (m.getParameterTypes().length == 0 && m.getReturnType() == cls
                            && (m.getModifiers() & Modifier.STATIC) != 0) {
                        m.setAccessible(true); getInstance = m; break;
                    }
                }
                if (getInstance == null) {
                    for (Field f : cls.getDeclaredFields()) {
                        if (f.getType() == cls && (f.getModifiers() & Modifier.STATIC) != 0) {
                            f.setAccessible(true); instanceField = f; break;
                        }
                    }
                }
                if (getInstance == null && instanceField == null) continue;
                Object client = null;
                try {
                    if (getInstance != null) client = getInstance.invoke(null);
                    else client = instanceField.get(null);
                } catch (Throwable ignored) { }
                if (client == null) continue;
                if (bindClient(client)) return;
            }
        } catch (Throwable ignored) { }
    }

    private static boolean hasPerspectiveType(Class<?> t) {
        return findPerspectiveMethod(t) != null || hasMethod(t, "getPerspective", "method_31044");
    }
    private static boolean hasCameraType(Class<?> t) {
        return hasMethod(t, "getCamera", "method_19418");
    }
    private static boolean hasMethod(Class<?> t, String... names) {
        for (Method m : t.getDeclaredMethods()) {
            if (m.getParameterTypes().length != 0) continue;
            for (String n : names) if (m.getName().equals(n)) return true;
        }
        return false;
    }
    private static Method findPerspectiveMethod(Class<?> cls) {
        for (Method m : cls.getDeclaredMethods()) {
            if (m.getParameterTypes().length != 0) continue;
            m.setAccessible(true);
            Class<?> rt = m.getReturnType();
            if (rt == null || rt.isPrimitive()) continue;
            boolean ok = false;
            for (Method m2 : rt.getDeclaredMethods()) {
                String name = m2.getName();
                if (name.equals("isFirstPerson") || name.equals("isFrontView")
                        || name.equals("method_31034") || name.equals("method_31035")) { ok = true; break; }
            }
            if (ok) return m;
        }
        return null;
    }

    private static boolean isActive(Object ref) {
        long now = System.currentTimeMillis();
        if (now - activeCheckAt < 40L) return activeCached;
        activeCheckAt = now;
        boolean result = false;
        try {
            if (ensureReady(ref)) {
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
        } catch (Throwable ignored) { }
        activeCached = result;
        return result;
    }

    private static boolean refreshForward(Object ref) {
        try {
            if (!ensureReady(ref)) return false;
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

    private static boolean isEnabledLive(Object ref) {
        long now = System.currentTimeMillis();
        if (now - lastPoll < 250L) return enabled;
        lastPoll = now;
        try {
            if (!ensureReady(ref)) return false;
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
                    try { p.load(in); } finally { in.close(); }
                    v = Boolean.parseBoolean(p.getProperty("enabled", "false").trim());
                }
                enabled = v;
            }
        } catch (Throwable ignored) { }
        return enabled;
    }

    private static boolean ensureFrustum(Object frustum) {
        Class<?> c = frustum.getClass();
        if (c != frustumClass) {
            Field x = findField(c, "field_20995", "x");
            Field y = findField(c, "field_20996", "y");
            Field z = findField(c, "field_20997", "z");
            if (x == null || y == null || z == null) {
                java.lang.reflect.Field[] ds = new java.lang.reflect.Field[3];
                int n = 0;
                for (java.lang.reflect.Field f : c.getDeclaredFields()) {
                    if (f.getType() == double.class && n < 3) {
                        f.setAccessible(true);
                        ds[n++] = f;
                    }
                }
                if (n >= 3) { x = ds[0]; y = ds[1]; z = ds[2]; }
            }
            if (x == null || y == null || z == null) return false;
            fFrustumX = x; fFrustumY = y; fFrustumZ = z;
            frustumClass = c;
        }
        return fFrustumX != null;
    }

    private static boolean ensureBox(Object box) {
        Class<?> c = box.getClass();
        if (c != boxClass) {
            Field minX = findField(c, "field_1323", "minX");
            Field minY = findField(c, "field_1322", "minY");
            Field minZ = findField(c, "field_1321", "minZ");
            Field maxX = findField(c, "field_1320", "maxX");
            Field maxY = findField(c, "field_1325", "maxY");
            Field maxZ = findField(c, "field_1324", "maxZ");
            if (minX == null || minY == null || minZ == null || maxX == null || maxY == null || maxZ == null) {
                java.lang.reflect.Field[] ds = new java.lang.reflect.Field[6];
                int n = 0;
                for (java.lang.reflect.Field f : c.getDeclaredFields()) {
                    if (f.getType() == double.class && n < 6) {
                        f.setAccessible(true);
                        ds[n++] = f;
                    }
                }
                if (n >= 6) {
                    minX = ds[0]; minY = ds[1]; minZ = ds[2];
                    maxX = ds[3]; maxY = ds[4]; maxZ = ds[5];
                }
            }
            if (minX == null || minY == null || minZ == null || maxX == null || maxY == null || maxZ == null) return false;
            fBoxMinX = minX; fBoxMinY = minY; fBoxMinZ = minZ;
            fBoxMaxX = maxX; fBoxMaxY = maxY; fBoxMaxZ = maxZ;
            boxClass = c;
        }
        return fBoxMinX != null;
    }

    private static Object invoke(Method m, Object target) {
        try { return m.invoke(target); } catch (Throwable ignored) { return null; }
    }
    private static Field findField(Class<?> cls, String... names) {
        for (Class<?> c = cls; c != null && c != Object.class; c = c.getSuperclass()) {
            for (int i = 0; i < names.length; i++) {
                try {
                    Field f = c.getDeclaredField(names[i]);
                    f.setAccessible(true);
                    return f;
                } catch (NoSuchFieldException ignored) { }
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
                } catch (NoSuchMethodException ignored) { }
            }
        }
        return null;
    }
}
