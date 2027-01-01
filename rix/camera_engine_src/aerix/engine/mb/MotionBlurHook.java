package aerix.engine.mb;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/**
 * Injected at the start of the game's GUI renderer, on the render thread. At that moment the
 * 3D world is already in the game's main render target and no HUD, chat or menu has been drawn
 * on top yet. The native blur only touches that world texture, then the game draws its GUI as
 * usual on top, so the GUI always stays sharp and is never blurred.
 */
public final class MotionBlurHook {
    private static boolean busy;
    private static long nextResolve;

    private static Object mc;
    private static Object gameRenderer;
    private static Field fGameRenderer;
    private static Method mGetMainTarget;
    private static boolean targetOnMc;
    private static Field fMainTarget;
    private static Method mColorTexture;
    private static Method mWidth;
    private static Method mHeight;
    private static Method mGlId;
    private static ClassLoader gameLoader;

    private MotionBlurHook() {
    }

    public static void beforeGui() {
        if (busy) return;
        busy = true;
        try {
            if (!MotionBlurNative.isAvailable()) return;
            long now = System.currentTimeMillis();
            if (mGlId == null) {
                if (now < nextResolve) return;
                if (!resolve()) {
                    nextResolve = now + 2000L;
                    return;
                }
            }
            Object target = mainTarget();
            if (target == null) return;
            Object tex = mColorTexture.invoke(target);
            if (tex == null) return;
            int w = ((Number) mWidth.invoke(tex, Integer.valueOf(0))).intValue();
            int h = ((Number) mHeight.invoke(tex, Integer.valueOf(0))).intValue();
            if (w < 64 || h < 64) return;
            int id = ((Number) mGlId.invoke(tex)).intValue();
            if (id <= 0) return;
            MotionBlurNative.preGui(id, w, h);
        } catch (Throwable ignored) {
            // a cosmetic effect must never break the game
        } finally {
            busy = false;
        }
    }

    private static Object mainTarget() throws Exception {
        Object owner;
        if (mGetMainTarget != null) {
            owner = targetOnMc ? mc : renderer();
            return owner == null ? null : mGetMainTarget.invoke(owner);
        }
        if (fMainTarget != null) {
            owner = renderer();
            return owner == null ? null : fMainTarget.get(owner);
        }
        return null;
    }

    private static Object renderer() throws Exception {
        if (gameRenderer != null) return gameRenderer;
        if (fGameRenderer == null || mc == null) return null;
        gameRenderer = fGameRenderer.get(mc);
        return gameRenderer;
    }

    private static boolean resolve() {
        try {
            ClassLoader cl = Thread.currentThread().getContextClassLoader();
            if (cl == null) cl = MotionBlurHook.class.getClassLoader();
            Class<?> mcClass = findClass(cl, "net.minecraft.client.Minecraft", "net.minecraft.class_310", "gfj");
            if (mcClass == null) return false;
            Object client = staticInstance(mcClass);
            if (client == null) return false;
            ClassLoader loader = mcClass.getClassLoader();
            if (loader != null) gameLoader = loader;

            Method getter = null;
            boolean onMc = false;
            Field targetField = null;
            Class<?> rtClass = null;

            // 1) Minecraft.getMainRenderTarget() (e.g. Fabric 1.21.11: method_1522)
            for (String name : new String[]{"getMainRenderTarget", "method_1522", "l"}) {
                Method m = noArg(mcClass, name);
                if (m != null && !m.getReturnType().isPrimitive() && colorTextureMethod(m.getReturnType()) != null) {
                    getter = m;
                    onMc = true;
                    rtClass = m.getReturnType();
                    break;
                }
            }

            Field grField = null;
            Object rendererObj = null;
            if (getter == null) {
                grField = field(mcClass, "gameRenderer", "field_1773");
                if (grField == null) {
                    for (Field cand : allFields(mcClass)) {
                        if (Modifier.isStatic(cand.getModifiers())) continue;
                        Class<?> t = cand.getType();
                        if (noArg(t, "mainRenderTarget", "getMainRenderTarget") != null
                                || noArg(t, "mainCamera", "getCamera", "method_19418") != null) {
                            grField = cand;
                            break;
                        }
                    }
                }
                if (grField == null) return false;
                grField.setAccessible(true);
                rendererObj = grField.get(client);
                if (rendererObj == null) return false;
                Class<?> rc = rendererObj.getClass();

                // 2) GameRenderer.mainRenderTarget() (e.g. 26.x named)
                for (String name : new String[]{"mainRenderTarget", "getMainRenderTarget"}) {
                    Method m = noArg(rc, name);
                    if (m != null && !m.getReturnType().isPrimitive() && colorTextureMethod(m.getReturnType()) != null) {
                        getter = m;
                        onMc = false;
                        rtClass = m.getReturnType();
                        mGetMainTarget = m;
                        break;
                    }
                }
                if (getter == null) {
                    // 3) GameRenderer.mainRenderTarget field (older/obfuscated versions)
                    Field tf = field(rc, "mainRenderTarget", "an");
                    if (tf == null) {
                        for (Field cand : allFields(rc)) {
                            if (Modifier.isStatic(cand.getModifiers())) continue;
                            if (colorTextureMethod(cand.getType()) != null) {
                                tf = cand;
                                break;
                            }
                        }
                    }
                    if (tf != null && colorTextureMethod(tf.getType()) != null) {
                        tf.setAccessible(true);
                        Object rt = tf.get(rendererObj);
                        if (rt == null) return false;
                        rtClass = tf.getType();
                        targetField = tf;
                    }
                }
            }

            if (rtClass == null) return false;
            Method color = colorTextureMethod(rtClass);
            if (color == null) return false;

            Object rt = null;
            if (getter != null) {
                Object owner = onMc ? client : rendererObj;
                if (owner == null) return false;
                rt = getter.invoke(owner);
            } else if (targetField != null) {
                rt = targetField.get(rendererObj);
            }
            if (rt == null) return false;
            Object tex = color.invoke(rt);
            if (tex == null) return false;
            if (!bindTexture(tex.getClass())) return false;

            mc = client;
            if (grField != null) {
                fGameRenderer = grField;
                gameRenderer = rendererObj;
            }
            mGetMainTarget = getter;
            targetOnMc = onMc;
            fMainTarget = targetField;
            mColorTexture = color;
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean bindTexture(Class<?> texClass) {
        try {
            Method w = texClass.getMethod("getWidth", int.class);
            Method h = texClass.getMethod("getHeight", int.class);
            w.setAccessible(true);
            h.setAccessible(true);
            mWidth = w;
            mHeight = h;
        } catch (Throwable t) {
            return false;
        }
        for (String name : new String[]{"glId", "getGlId", "method_68427", "a"}) {
            Method m = noArg(texClass, name);
            if (m != null && m.getReturnType() == int.class) {
                mGlId = m;
                break;
            }
        }
        return mGlId != null;
    }

    private static Method colorTextureMethod(Class<?> rtClass) {
        for (String name : new String[]{"getColorTexture", "method_30277", "c"}) {
            Method m = noArg(rtClass, name);
            if (m != null && !m.getReturnType().isPrimitive() && m.getReturnType() != void.class) {
                return m;
            }
        }
        for (Method m : allMethods(rtClass)) {
            if (m.getParameterTypes().length != 0) continue;
            Class<?> rt = m.getReturnType();
            if (rt != null && rt.getSimpleName().endsWith("GpuTexture")) {
                m.setAccessible(true);
                return m;
            }
        }
        return null;
    }

    private static Object staticInstance(Class<?> cls) {
        for (String name : new String[]{"getInstance", "method_1551"}) {
            Method m = noArg(cls, name);
            if (m == null || !Modifier.isStatic(m.getModifiers())) continue;
            if (!cls.isAssignableFrom(m.getReturnType())) continue;
            try {
                Object value = m.invoke(null);
                if (value != null) return value;
            } catch (Throwable ignored) {
            }
        }
        for (Field f : allFields(cls)) {
            if (!Modifier.isStatic(f.getModifiers()) || !cls.isAssignableFrom(f.getType())) continue;
            try {
                f.setAccessible(true);
                Object value = f.get(null);
                if (value != null) return value;
            } catch (Throwable ignored) {
            }
        }
        // Obfuscated Minecraft client (e.g. vanilla 1.21.11): the singleton getter name is obfuscated.
        for (Method m : allMethods(cls)) {
            if (!Modifier.isStatic(m.getModifiers()) || m.getParameterTypes().length != 0) continue;
            if (!cls.isAssignableFrom(m.getReturnType())) continue;
            try {
                m.setAccessible(true);
                Object value = m.invoke(null);
                if (value != null) return value;
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static Class<?> findClass(ClassLoader cl, String... names) {
        ClassLoader[] loaders = new ClassLoader[]{cl, ClassLoader.getSystemClassLoader(), MotionBlurHook.class.getClassLoader()};
        for (ClassLoader loader : loaders) {
            if (loader == null) continue;
            for (String name : names) {
                try {
                    return Class.forName(name, false, loader);
                } catch (Throwable ignored) {
                }
            }
        }
        return null;
    }

    private static Method noArg(Class<?> cls, String... names) {
        for (Method m : allMethods(cls)) {
            if (m.getParameterTypes().length != 0) continue;
            for (String name : names) {
                if (m.getName().equals(name)) {
                    m.setAccessible(true);
                    return m;
                }
            }
        }
        return null;
    }

    private static Method[] allMethods(Class<?> cls) {
        try {
            return cls.getMethods();
        } catch (Throwable t) {
            return cls.getDeclaredMethods();
        }
    }

    private static Field field(Class<?> cls, String... names) {
        for (Class<?> c = cls; c != null && c != Object.class; c = c.getSuperclass()) {
            for (String name : names) {
                try {
                    Field f = c.getDeclaredField(name);
                    f.setAccessible(true);
                    return f;
                } catch (Throwable ignored) {
                }
            }
        }
        return null;
    }

    private static Field[] allFields(Class<?> cls) {
        java.util.ArrayList<Field> out = new java.util.ArrayList<Field>();
        for (Class<?> c = cls; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                for (Field f : c.getDeclaredFields()) out.add(f);
            } catch (Throwable ignored) {
            }
        }
        return out.toArray(new Field[0]);
    }
}
