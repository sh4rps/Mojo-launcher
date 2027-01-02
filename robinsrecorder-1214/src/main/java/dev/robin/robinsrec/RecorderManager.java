package dev.robin.robinsrec;

import dev.robin.robinsrec.mixin.FramebufferAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;

import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;

/**
 * Recording state machine and the render-thread capture path.
 *
 * Capture: one GPU blit of the finished Minecraft frame into a small capture framebuffer at the
 * chosen size, then one glReadPixels into a reusable direct buffer (only when the target frame
 * interval is reached). Conversion to YUV and the hardware encode run on a separate encoder
 * thread. If the encoder falls behind, frames are dropped instead of slowing the game down.
 */
public final class RecorderManager {
    public enum State { IDLE, STARTING, RECORDING, PAUSED, STOPPING }

    private static final int BUFFER_COUNT = 3;

    private static volatile State state = State.IDLE;
    private static volatile String lastError = "";
    private static volatile String lastSavedName = "";
    private static volatile long lastSavedBytes = 0;
    private static volatile long startedAtNs = 0;
    private static volatile long pausedAtNs = 0;
    private static volatile long pausedTotalNs = 0;
    private static volatile Session session;

    private RecorderManager() {
    }

    public static boolean isActive() {
        State s = state;
        return s == State.STARTING || s == State.RECORDING || s == State.PAUSED || s == State.STOPPING;
    }

    public static State state() {
        return state;
    }

    public static String lastError() {
        return lastError;
    }

    public static String lastSavedName() {
        return lastSavedName;
    }

    public static String lastSavedSizeText() {
        long b = lastSavedBytes;
        if (b <= 0) return "0 MB";
        return String.format(Locale.US, "%.1f MB", b / (1024.0 * 1024.0));
    }

    public static long elapsedMs() {
        if (startedAtNs == 0) return 0;
        long now = (state == State.PAUSED && pausedAtNs != 0) ? pausedAtNs : System.nanoTime();
        long ms = (now - startedAtNs - pausedTotalNs) / 1_000_000L;
        return Math.max(0L, ms);
    }

    public static String formatTime() {
        long sec = elapsedMs() / 1000L;
        return String.format(Locale.US, "%02d:%02d", sec / 60L, sec % 60L);
    }

    private static int align16(int v) {
        int a = (v / 16) * 16;
        if (a < 16) a = 16;
        return a;
    }

    public static synchronized boolean start(MinecraftClient client) {
        if (state != State.IDLE) return false;
        lastError = "";
        try {
            if (client == null) throw new Exception("Game not ready");
            int srcW = client.getWindow().getFramebufferWidth();
            int srcH = client.getWindow().getFramebufferHeight();
            if (srcW <= 0 || srcH <= 0) throw new Exception("Screen size not ready yet");
            RecorderConfig cfg = RecorderConfig.get();
            int shortSide = Math.min(cfg.shortSide, Math.min(srcW, srcH));
            boolean landscape = srcW >= srcH;
            int shortA = align16(shortSide);
            double aspect = Math.max(srcW, srcH) / (double) Math.min(srcW, srcH);
            int longA = align16((int) Math.round(shortSide * aspect));
            int dstW = landscape ? longA : shortA;
            int dstH = landscape ? shortA : longA;

            Path baseDir = client.runDirectory.toPath().resolve("robins-recorder");
            Files.createDirectories(baseDir);
            String name = "RobinRec_" + new java.text.SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new java.util.Date()) + ".mp4";
            Path file = baseDir.resolve(name);

            Session s = new Session(baseDir, name, file, dstW, dstH, cfg.fps, cfg.bitrateMbps * 1_000_000);
            session = s;
            startedAtNs = System.nanoTime();
            pausedAtNs = 0;
            pausedTotalNs = 0;
            state = State.STARTING;
            System.out.println("[robinsrec] start " + dstW + "x" + dstH + " @" + cfg.fps + "fps " + cfg.bitrateMbps + "Mbps -> " + file);
            s.start();
            return true;
        } catch (Throwable t) {
            String msg = t.getMessage();
            lastError = msg != null ? msg : String.valueOf(t);
            System.out.println("[robinsrec] start failed: " + lastError);
            state = State.IDLE;
            return false;
        }
    }

    public static void pause() {
        if (state == State.RECORDING) {
            pausedAtNs = System.nanoTime();
            state = State.PAUSED;
        }
    }

    public static void resume() {
        if (state == State.PAUSED) {
            long now = System.nanoTime();
            if (pausedAtNs != 0) pausedTotalNs += now - pausedAtNs;
            pausedAtNs = 0;
            Session s = session;
            if (s != null) s.lastCaptureNs = 0;
            state = State.RECORDING;
        }
    }

    public static void stop() {
        Session s;
        synchronized (RecorderManager.class) {
            if (state == State.IDLE || state == State.STOPPING) return;
            state = State.STOPPING;
            s = session;
        }
        if (s != null) s.requestStop();
    }

    public static void shutdown(long timeoutMs) {
        try {
            stop();
            Session s = session;
            if (s != null && s.encoder != null) s.encoder.join(timeoutMs);
        } catch (Throwable ignored) {
        }
    }

    /** Called at the end of GameRenderer.render on the render thread. Never throws. */
    public static void onFrameEnd() {
        Session s = session;
        if (s == null) return;
        try {
            State st = state;
            if (st == State.IDLE) {
                s.cleanupGl();
                if (session == s) session = null;
                return;
            }
            if (st != State.RECORDING || !s.encoderReady) return;
            long now = System.nanoTime();
            long interval = 1_000_000_000L / s.targetFps;
            if (s.lastCaptureNs != 0 && now - s.lastCaptureNs < interval) return;
            if (!s.ensureGl()) return;
            ByteBuffer buf = s.freeBuffs.poll();
            if (buf == null) {
                s.dropped++;
                return;
            }
            if (!s.capture(buf)) {
                s.freeBuffs.offer(buf);
                return;
            }
            long ptsUs = (now - startedAtNs - pausedTotalNs) / 1000L;
            if (ptsUs < 0) ptsUs = 0;
            if (ptsUs <= s.lastPtsUs) ptsUs = s.lastPtsUs + 1;
            if (!s.queue.offer(new Frame(buf, ptsUs))) {
                s.freeBuffs.offer(buf);
                s.dropped++;
                return;
            }
            s.lastPtsUs = ptsUs;
            s.lastCaptureNs = now;
            s.captured++;
        } catch (Throwable t) {
            String msg = t.getMessage();
            lastError = "Capture error: " + (msg != null ? msg : String.valueOf(t));
            stop();
        }
    }

    /** Small REC / PAUSED indicator drawn by the HUD mixin. */
    public static void renderHud(DrawContext ctx) {
        State st = state;
        if (st != State.RECORDING && st != State.PAUSED && st != State.STARTING) return;
        try {
            MinecraftClient client = MinecraftClient.getInstance();
            String label;
            int color;
            if (st == State.PAUSED) {
                label = "PAUSED  " + formatTime();
                color = 0xFFFF55;
            } else if (st == State.RECORDING) {
                label = "REC  " + formatTime();
                color = 0xFFFF5555;
            } else {
                label = "REC  STARTING";
                color = 0xFFFFAA00;
            }
            int tw = client.textRenderer.getWidth(label);
            ctx.fill(4, 4, 4 + tw + 10, 20, 0x90000000);
            ctx.drawTextWithShadow(client.textRenderer, label, 9, 8, color);
        } catch (Throwable ignored) {
            // a cosmetic indicator must never break rendering
        }
    }

    private static final class Frame {
        final ByteBuffer buffer;
        final long ptsUs;

        Frame(ByteBuffer buffer, long ptsUs) {
            this.buffer = buffer;
            this.ptsUs = ptsUs;
        }
    }

    private static final class Session {
        final Path baseDir;
        final String name;
        final Path file;
        final int width;
        final int height;
        final int targetFps;
        final int bitrate;

        final ArrayBlockingQueue<Frame> queue = new ArrayBlockingQueue<>(BUFFER_COUNT + 2);
        final ConcurrentLinkedQueue<ByteBuffer> freeBuffs = new ConcurrentLinkedQueue<>();

        volatile boolean encoderReady;
        volatile boolean stopRequested;
        volatile long handle;
        volatile long lastPtsUs = -1;
        volatile int queuedFrames;
        volatile int dropped;
        volatile String saveError;
        volatile boolean savedOk;
        volatile String completionMessage;
        volatile boolean notified;
        Thread encoder;

        // render-thread fields
        long lastCaptureNs;
        int captured = 0;
        int fbo = 0;
        int tex = 0;
        boolean glReady;
        boolean glCleaned;

        Session(Path baseDir, String name, Path file, int width, int height, int targetFps, int bitrate) {
            this.baseDir = baseDir;
            this.name = name;
            this.file = file;
            this.width = width;
            this.height = height;
            this.targetFps = targetFps;
            this.bitrate = bitrate;
            int bytes = width * height * 4;
            for (int i = 0; i < BUFFER_COUNT; i++) {
                freeBuffs.offer(ByteBuffer.allocateDirect(bytes));
            }
        }

        void start() {
            encoder = new Thread(this::encoderLoop, "robinsrec-encoder");
            encoder.setDaemon(true);
            encoder.start();
        }

        void requestStop() {
            stopRequested = true;
        }

        private void encoderLoop() {
            boolean ok = false;
            try {
                long h = NativeRecorder.create(baseDir, width, height, targetFps, bitrate, file.toAbsolutePath().toString());
                handle = h;
                if (h == 0) throw new Exception("Could not start hardware encoder");
                if (!stopRequested) {
                    encoderReady = true;
                    state = State.RECORDING;
                }
                while (true) {
                    Frame f = queue.poll(40L, TimeUnit.MILLISECONDS);
                    if (f != null) {
                        try {
                            int rc = NativeRecorder.encode(handle, f.buffer, f.ptsUs);
                            if (rc < 0) throw new Exception("Encoder error " + rc);
                            queuedFrames++;
                        } catch (Throwable t) {
                            saveError = t.getMessage() != null ? t.getMessage() : String.valueOf(t);
                            stopRequested = true;
                        } finally {
                            freeBuffs.offer(f.buffer);
                        }
                    }
                    if (stopRequested && queue.isEmpty()) break;
                }
                int rc = NativeRecorder.stop(handle);
                handle = 0;
                if (rc == 0 && queuedFrames > 0) {
                    long size = Files.size(file);
                    savedOk = true;
                    ok = true;
                    lastSavedName = name;
                    lastSavedBytes = size;
                    completionMessage = "Saved: " + name + " (" + String.format(Locale.US, "%.1f MB", size / (1024.0 * 1024.0)) + ")";
                    System.out.println("[robinsrec] " + completionMessage);
                } else if (saveError == null) {
                    saveError = queuedFrames == 0 ? "Nothing was recorded" : "Recording could not be finished";
                }
            } catch (Throwable t) {
                saveError = t.getMessage() != null ? t.getMessage() : String.valueOf(t);
                System.out.println("[robinsrec] encoder error: " + saveError);
                t.printStackTrace(System.out);
            } finally {
                encoderReady = false;
                if (handle != 0) {
                    try {
                        long old = handle;
                        handle = 0;
                        NativeRecorder.stop(old);
                    } catch (Throwable ignored) {
                    }
                }
                if (!ok) {
                    try {
                        Files.deleteIfExists(file);
                    } catch (Throwable ignored) {
                    }
                    if (saveError != null && !saveError.isEmpty()) {
                        lastError = saveError;
                        completionMessage = "Robin's Recorder: " + saveError;
                        System.out.println("[robinsrec] failed: " + saveError);
                    }
                }
                state = State.IDLE;
            }
        }

        // ---------- render thread only ----------

        boolean ensureGl() {
            if (glReady) return true;
            int prevTex = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            int prevDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
            int prevRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
            try {
                tex = GL11.glGenTextures();
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, tex);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, width, height, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
                fbo = GL30.glGenFramebuffers();
                GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbo);
                GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, tex, 0);
                int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
                if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
                    throw new IllegalStateException("Capture framebuffer incomplete (0x" + Integer.toHexString(status) + ")");
                }
                glReady = true;
                return true;
            } finally {
                GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, prevDraw);
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, prevRead);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex);
            }
        }

        boolean capture(ByteBuffer buf) {
            MinecraftClient client = MinecraftClient.getInstance();
            Framebuffer fb = client.getFramebuffer();
            if (fb == null) return false;
            FramebufferAccessor acc = (FramebufferAccessor) (Object) fb;
            int mainFbo = acc.robinsrec$getFbo();
            int srcW = acc.robinsrec$getTextureWidth();
            int srcH = acc.robinsrec$getTextureHeight();
            if (mainFbo == 0 || srcW <= 0 || srcH <= 0) return false;

            int prevRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
            int prevDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
            boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
            boolean discard = GL11.glIsEnabled(GL30.GL_RASTERIZER_DISCARD);
            try {
                if (scissor) GL11.glDisable(GL11.GL_SCISSOR_TEST);
                if (discard) GL11.glDisable(GL30.GL_RASTERIZER_DISCARD);
                GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1);
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, mainFbo);
                GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, fbo);
                GL30.glBlitFramebuffer(0, 0, srcW, srcH, 0, 0, width, height, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, fbo);
                buf.clear();
                GL11.glReadPixels(0, 0, width, height, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buf);
                return true;
            } finally {
                if (discard) GL11.glEnable(GL30.GL_RASTERIZER_DISCARD);
                if (scissor) GL11.glEnable(GL11.GL_SCISSOR_TEST);
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, prevRead);
                GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, prevDraw);
            }
        }

        void cleanupGl() {
            if (glCleaned) return;
            glCleaned = true;
            if (fbo != 0) {
                try {
                    GL30.glDeleteFramebuffers(fbo);
                } catch (Throwable ignored) {
                }
                fbo = 0;
            }
            if (tex != 0) {
                try {
                    GL11.glDeleteTextures(tex);
                } catch (Throwable ignored) {
                }
                tex = 0;
            }
        }
    }
}
