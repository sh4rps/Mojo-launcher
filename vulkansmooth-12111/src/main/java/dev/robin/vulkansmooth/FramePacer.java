package dev.robin.vulkansmooth;

import net.minecraft.client.Minecraft;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.concurrent.locks.LockSupport;

/** Evens out frame times: frames that finish faster than the device can keep up are held back to a steady pace. Also logs stutter stats. */
public final class FramePacer {
    private FramePacer() { }
    private static final int N = 180;
    private static final long[] ring = new long[N];
    private static int idx = 0, filled = 0;
    private static long t0;
    private static final long[] sorted = new long[N];
    // stats window
    private static long winStart = System.nanoTime(), winFrames = 0, winSum = 0, winSpikes = 0, winMax = 0, lastGcMs = gcMs();

    private static long gcMs() {
        long s = 0;
        try { for (GarbageCollectorMXBean b : ManagementFactory.getGarbageCollectorMXBeans()) s += Math.max(0, b.getCollectionTime()); } catch (Throwable ignored) { }
        return s;
    }

    public static void begin() { t0 = System.nanoTime(); }

    public static void end() {
        long now = System.nanoTime();
        long work = now - t0;
        if (t0 == 0 || work <= 0 || work > 2_000_000_000L) return;
        ring[idx] = work; idx = (idx + 1) % N; if (filled < N) filled++;

        int lvl = Smooth.level;
        if (lvl > 0 && filled >= 60) {
            Minecraft mc = Minecraft.getInstance();
            boolean vsync = false;
            try { vsync = mc.options.enableVsync().get(); } catch (Throwable ignored) { }
            if (!vsync && mc.isWindowActive() && mc.level != null) {
                System.arraycopy(ring, 0, sorted, 0, filled);
                Arrays.sort(sorted, 0, filled);
                double p = lvl == 1 ? 0.70 : 0.92;
                long target = sorted[Math.min(filled - 1, (int) (filled * p))];
                target = Math.min(target, 50_000_000L); // never pace below 20 fps
                long wait = target - work;
                if (wait > 200_000L) sleepUntil(now + wait);
            }
        }
        stats(System.nanoTime() - t0);
    }

    private static void sleepUntil(long deadline) {
        long left;
        while ((left = deadline - System.nanoTime()) > 400_000L) LockSupport.parkNanos(left - 300_000L);
        while (System.nanoTime() < deadline) Thread.onSpinWait();
    }

    private static void stats(long frame) {
        winFrames++; winSum += frame; if (frame > 33_000_000L) winSpikes++; if (frame > winMax) winMax = frame;
        long now = System.nanoTime();
        if (now - winStart >= 60_000_000_000L) {
            long gc = gcMs();
            Smooth.log(String.format("last 60s: %d frames, avg %.1f ms, worst %.0f ms, frames over 33 ms: %d, GC pause time: %d ms, mode: %s",
                    winFrames, winSum / 1e6 / Math.max(1, winFrames), winMax / 1e6, winSpikes, gc - lastGcMs, Smooth.NAMES[Smooth.level]));
            lastGcMs = gc; winStart = now; winFrames = 0; winSum = 0; winSpikes = 0; winMax = 0;
        }
    }
}
