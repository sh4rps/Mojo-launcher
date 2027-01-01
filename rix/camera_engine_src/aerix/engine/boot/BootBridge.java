package aerix.engine.boot;

import java.lang.reflect.Method;

/**
 * Tiny bridge placed in the bootstrap class loader. Injected game classes call this class only,
 * so the game class loader never has to load our agent classes directly (Fabric blocks that).
 * The real work stays in the system-loaded agent classes and is reached through reflection.
 */
public final class BootBridge {
    private static Method mBehind;
    private static Method mBeforeGui;
    private static boolean failedBehind;
    private static boolean failedGui;

    private BootBridge() {
    }

    private static Class<?> agentClass(String name) {
        // Bootstrap first: the agent jar is appended to the bootstrap search, so all
        // agent classes are visible there even when the game/system class loader cannot see them.
        try {
            Class<?> c = Class.forName(name, true, null);
            if (c != null) return c;
        } catch (Throwable ignored) {
        }
        try {
            ClassLoader cl = ClassLoader.getSystemClassLoader();
            if (cl != null) {
                try {
                    return Class.forName(name, true, cl);
                } catch (Throwable ignored) {
                }
            }
            ClassLoader ctx = Thread.currentThread().getContextClassLoader();
            if (ctx != null) {
                try {
                    return Class.forName(name, true, ctx);
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    public static boolean behind(Object frustum, Object box) {
        try {
            Method m = mBehind;
            if (m == null) {
                if (failedBehind) return false;
                Class<?> c = agentClass("aerix.engine.cam.CamBridge");
                if (c == null) {
                    failedBehind = true;
                    return false;
                }
                m = c.getMethod("behind", Object.class, Object.class);
                mBehind = m;
            }
            Object result = m.invoke(null, frustum, box);
            return result instanceof Boolean && ((Boolean) result).booleanValue();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void beforeGui() {
        try {
            Method m = mBeforeGui;
            if (m == null) {
                if (failedGui) return;
                Class<?> c = agentClass("aerix.engine.mb.MotionBlurHook");
                if (c == null) {
                    failedGui = true;
                    return;
                }
                m = c.getMethod("beforeGui");
                mBeforeGui = m;
            }
            m.invoke(null);
        } catch (Throwable ignored) {
            // a cosmetic effect must never break the game
        }
    }
}
