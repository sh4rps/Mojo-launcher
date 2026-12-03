package dev.robin.fbtouch;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Thin reflection layer over Flashback's public API, so a Flashback version change only disables a button. */
final class Fb {
    private static Class<?> flashback;

    private Fb() {}

    static Class<?> cls() throws Exception {
        if (flashback == null) flashback = Class.forName("com.moulberry.flashback.Flashback");
        return flashback;
    }

    static Object call(String name, Class<?>[] types, Object... args) throws Exception {
        Method m = cls().getMethod(name, types);
        return m.invoke(null, args);
    }

    static boolean isInReplay() {
        try { return (boolean) call("isInReplay", new Class<?>[0]); } catch (Throwable t) { return false; }
    }

    static Object recorder() {
        try { Field f = cls().getField("RECORDER"); return f.get(null); } catch (Throwable t) { return null; }
    }

    static boolean isRecording() { return recorder() != null; }

    static boolean isRecordingPaused() {
        Object r = recorder();
        if (r == null) return false;
        try { return (boolean) r.getClass().getMethod("isPaused").invoke(r); } catch (Throwable t) { return false; }
    }

    static void startRecording() throws Exception { call("startRecordingReplay", new Class<?>[0]); }
    static void pauseRecording(boolean p) throws Exception { call("pauseRecordingReplay", new Class<?>[]{boolean.class}, p); }
    static void finishRecording() throws Exception { call("finishRecordingReplay", new Class<?>[0]); }
    static void cancelRecording() throws Exception { call("cancelRecordingReplay", new Class<?>[0]); }

    static Path replayFolder() throws Exception { return (Path) call("getReplayFolder", new Class<?>[0]); }
    static void openReplay(Path p) throws Exception { call("openReplayWorld", new Class<?>[]{Path.class}, p); }

    static Object replayServer() {
        try { return call("getReplayServer", new Class<?>[0]); } catch (Throwable t) { return null; }
    }

    static boolean replayPaused() {
        Object s = replayServer();
        if (s == null) return true;
        try { return s.getClass().getField("replayPaused").getBoolean(s); } catch (Throwable t) { return true; }
    }

    static void setReplayPaused(boolean p) throws Exception {
        Object s = replayServer();
        if (s != null) s.getClass().getField("replayPaused").setBoolean(s, p);
    }

    static int tick() {
        Object s = replayServer();
        try { return s == null ? 0 : (int) s.getClass().getMethod("getReplayTick").invoke(s); } catch (Throwable t) { return 0; }
    }

    static int totalTicks() {
        Object s = replayServer();
        try { return s == null ? 0 : (int) s.getClass().getMethod("getTotalReplayTicks").invoke(s); } catch (Throwable t) { return 0; }
    }

    static void seekTo(int tick) throws Exception {
        Object s = replayServer();
        if (s == null) return;
        int t = Math.max(0, Math.min(tick, Math.max(0, totalTicks())));
        s.getClass().getMethod("goToReplayTick", int.class).invoke(s, t);
    }

    /** Replay zip files, newest first. */
    static List<Path> listReplays() throws Exception {
        List<Path> out = new ArrayList<>();
        Path dir = replayFolder();
        if (dir != null && Files.isDirectory(dir)) {
            try (DirectoryStream<Path> ds = Files.newDirectoryStream(dir, "*.zip")) {
                for (Path p : ds) out.add(p);
            }
        }
        out.sort(Comparator.comparingLong((Path p) -> p.toFile().lastModified()).reversed());
        return out;
    }
}
