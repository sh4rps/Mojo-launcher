package aerix.engine.mb;

/** JNI bridge for the in-game world motion blur (libaerix_motionblur.so, already loaded by libglfw). */
public final class MotionBlurNative {
    private static final boolean AVAILABLE;

    static {
        boolean ok = false;
        try {
            System.loadLibrary("aerix_motionblur");
            ok = true;
        } catch (Throwable ignored) {
        }
        AVAILABLE = ok;
    }

    private MotionBlurNative() {
    }

    public static boolean isAvailable() {
        return AVAILABLE;
    }

    /** Called on the render thread after the 3D world is rendered and before any GUI draws. */
    public static native void preGui(int textureId, int width, int height);
}
