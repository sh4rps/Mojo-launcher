package dev.robin.robinsrec;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * JNI bridge to the small Android arm64 native encoder (librobinsrec.so).
 * The library uses Android's NDK MediaCodec (AMediaCodec) and MediaMuxer (AMediaMuxer):
 * hardware H.264 encoding straight into an MP4 file, no FFmpeg, no CPU encoder.
 */
public final class NativeRecorder {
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
        try {
            Path dir = baseDir.resolve("native");
            Files.createDirectories(dir);
            Path so = dir.resolve("librobinsrec.so");
            try (InputStream in = NativeRecorder.class.getResourceAsStream("/assets/robinsrec/lib/arm64-v8a/librobinsrec.so")) {
                if (in == null) throw new Exception("Native encoder library is missing from the mod jar");
                Files.copy(in, so, StandardCopyOption.REPLACE_EXISTING);
            }
            System.load(so.toAbsolutePath().toString());
            loaded = true;
        } catch (Throwable t) {
            loadError = "Native encoder load failed: " + t.getMessage();
            throw new Exception(loadError, t);
        }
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
