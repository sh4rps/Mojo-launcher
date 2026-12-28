package dev.rix.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Box;
import org.joml.Vector3f;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * 1st Person Camera Render.
 *
 * In first person and in the front ("2nd person") view only what the camera can see is drawn:
 * entities, block entities, particles and chunk sections that are completely behind the camera
 * are skipped. The normal third-person (behind) view is left exactly as it is.
 *
 * The launcher writes config/rix_camera_render.properties. This polls that file, so the Renderer
 * tab switch and the in-game Quick Settings switch apply at once, also while the game is running.
 */
public final class CamCull {
    private CamCull() { }

    private static final Path LIVE = FabricLoader.getInstance().getConfigDir().resolve("rix_camera_render.properties");
    private static long stamp = Long.MIN_VALUE;
    private static long lastPoll;
    private static boolean liveOn;
    private static volatile boolean enabled;

    /** True in first person and front (second-person) view while the switch is ON. */
    public static boolean active(MinecraftClient mc) {
        poll();
        if (!enabled || mc == null || mc.player == null || mc.world == null) return false;
        Perspective p = mc.options.getPerspective();
        if (p == null) return false;
        // 1st person + front view ("2nd person"): camera-only render. Standard 3rd person: normal.
        return p == Perspective.FIRST_PERSON || p == Perspective.THIRD_PERSON_FRONT;
    }

    public static boolean active() {
        return active(MinecraftClient.getInstance());
    }

    public static boolean isOn() {
        poll();
        return enabled;
    }

    private static void writeLive(boolean v) {
        try {
            Properties p = new Properties();
            p.setProperty("enabled", Boolean.toString(v));
            p.setProperty("time", Long.toString(System.currentTimeMillis()));
            try (OutputStream out = Files.newOutputStream(LIVE)) { p.store(out, "Rix 1st Person Camera Render"); }
            stamp = Files.isRegularFile(LIVE) ? Files.getLastModifiedTime(LIVE).toMillis() : -1L;
            liveOn = v;
        } catch (Throwable ignored) { }
    }

    /** Polls the launcher-written live config and updates the module state. */
    private static void poll() {
        long nowMs = System.currentTimeMillis();
        if (nowMs - lastPoll < 250L) return;
        lastPoll = nowMs;
        try {
            long now = Files.isRegularFile(LIVE) ? Files.getLastModifiedTime(LIVE).toMillis() : -1L;
            if (now != stamp) {
                stamp = now;
                boolean v = false;
                if (now >= 0) {
                    Properties p = new Properties();
                    try (InputStream in = Files.newInputStream(LIVE)) { p.load(in); }
                    v = Boolean.parseBoolean(p.getProperty("enabled", "false").trim());
                }
                liveOn = v;
                Cfg.set("camrender.on", v);
            }
        } catch (Throwable ignored) { }
        enabled = stamp >= 0 ? liveOn : Cfg.b("camrender.on", false);
    }

    private static Vector3f forward(MinecraftClient mc) {
        Camera cam = mc.gameRenderer.getCamera();
        return new Vector3f(0f, 0f, -1f).rotate(cam.getRotation());
    }

    /** True when the whole box is behind the camera plane, so nothing in it can be on screen. */
    public static boolean behind(Box box) {
        if (box == null) return false;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!active(mc)) return false;
        Camera cam = mc.gameRenderer.getCamera();
        Vector3f f = forward(mc);
        double cx = cam.getCameraPos().x, cy = cam.getCameraPos().y, cz = cam.getCameraPos().z;
        double nearest = -Double.MAX_VALUE;
        for (int i = 0; i < 8; i++) {
            double x = (i & 1) == 0 ? box.minX : box.maxX;
            double y = (i & 2) == 0 ? box.minY : box.maxY;
            double z = (i & 4) == 0 ? box.minZ : box.maxZ;
            double d = (x - cx) * f.x + (y - cy) * f.y + (z - cz) * f.z;
            if (d > nearest) nearest = d;
        }
        return nearest < -0.25;
    }
}
