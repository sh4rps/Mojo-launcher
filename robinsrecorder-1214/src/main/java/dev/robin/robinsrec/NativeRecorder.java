package dev.robin.robinsrec;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * JNI bridge to the small Android arm64 native encoder (librobinsrec.so).
 * The library uses Android's NDK MediaCodec (AMediaCodec) and MediaMuxer (AMediaMuxer):
 * hardware H.264 encoding straight into an MP4 file, no FFmpeg, no CPU encoder.
 *
 * Android's linker only loads .so files from app-internal storage (the launcher's cache dir),
 * not from the game folder on /storage/emulated/0. So the library is extracted to the app
 * cache first (java.io.tmpdir), and the game folder is only a fallback for launchers that
 * allow it.
 */
public final class NativeRecorder {
    private static final String LIB_RESOURCE = "/assets/robinsrec/lib/arm64-v8a/librobinsrec.so";
    private static boolean loaded;
    private static String loadError;

    private NativeRecorder() {
    }

    private static synchronized void ensureLoaded(Path baseDir) throws Exception {
        if (loaded) return;
        if (loadError != null) throw new Exception(loadError);
        String arch = System.getProperty("os.arch", "");
        String os = System.getProperty("os.name", "");
        boolean arm64 = arch.contains("aarch64") || arch.contains("arm64");
        boolean linux = os.toLowerCase().contains("linux");
        if (!arm64 || !linux) {
            loadError = "Robin's Recorder needs Android arm64 (found " + os + " " + arch + ")";
            throw new Exception(loadError);
        }
        Set<Path> dirs = new LinkedHashSet<>();
        String tmp = System.getProperty("java.io.tmpdir", "");
        if (!tmp.isEmpty()) dirs.add(Paths.get(tmp, "robinsrec-native"));
        String lwjglDir = System.getProperty("org.lwjgl.system.SharedLibraryExtractPath", "");
        if (!lwjglDir.isEmpty()) dirs.add(Paths.get(lwjglDir, "robinsrec-native"));
        dirs.add(baseDir.resolve("native"));

        String lastMsg = "unknown error";
        for (Path dir : dirs) {
            try {
                Path so = dir.resolve("librobinsrec.so").toAbsolutePath();
                Files.createDirectories(dir);
                try (InputStream in = NativeRecorder.class.getResourceAsStream(LIB_RESOURCE)) {
                    if (in == null) throw new Exception("Native encoder library is missing from the mod jar");
                    Files.copy(in, so, StandardCopyOption.REPLACE_EXISTING);
                }
                System.load(so.toString());
                loaded = true;
                loadError = null;
                System.out.println("[robinsrec] native encoder loaded from " + so);
                return;
            } catch (Throwable t) {
                lastMsg = t.getMessage() != null ? t.getMessage() : String.valueOf(t);
                System.out.println("[robinsrec] native load from " + dir + " failed: " + lastMsg);
            }
        }
        loadError = "Native encoder load failed: " + lastMsg;
        System.out.println("[robinsrec] " + loadError);
        throw new Exception(loadError);
    }

    public static long create(Path baseDir, int width, int height, int fps, int bitrate, String path) throws Exception {
        ensureLoaded(baseDir);
        return nativeCreate(width, height, fps, bitrate, path);
    }

    public static int encode(long handle, ByteBuffer rgba, long ptsUs) throws Exception {
        return nativeEncode(handle, rgba, ptsUs);
    }

    public static int stop(long handle) throws Exception {
        return nativeStop(handle);
    }

    private static native long nativeCreate(int width, int height, int fps, int bitrate, String path);

    private static native int nativeEncode(long handle, ByteBuffer rgba, long ptsUs);

    private static native int nativeStop(long handle);
}
