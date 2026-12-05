package dev.robin.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.util.math.MathHelper;

/** Zoom and free look state. */
public final class Cam {
    private Cam() { }
    public static boolean zoomOn, zoomToggled, freeOn;
    public static float zoomCur = 1f, flYaw, flPitch;

    public static void tick(MinecraftClient mc, KeyBinding zoomKey, KeyBinding freeKey) {
        boolean toggleZoom = Cfg.i("zoom.mode", 0) == 1;
        if (toggleZoom) { while (zoomKey.wasPressed()) zoomToggled = !zoomToggled; zoomOn = zoomToggled; }
        else { while (zoomKey.wasPressed()) { } zoomOn = zoomKey.isPressed(); }
        if (mc.currentScreen != null || !Mods.on("zoom")) { zoomOn = false; zoomToggled = false; }

        boolean was = freeOn;
        if (Cfg.i("freelook.mode", 1) == 1) { while (freeKey.wasPressed()) freeOn = !freeOn; }
        else { while (freeKey.wasPressed()) { } freeOn = freeKey.isPressed(); }
        if (mc.currentScreen != null || mc.player == null || !Mods.on("freelook")) freeOn = false;
        if (freeOn && !was && mc.player != null) { flYaw = mc.player.getYaw(); flPitch = mc.player.getPitch(); }
    }

    public static float zoomMult() {
        float target = zoomOn ? Math.max(1.5f, Cfg.i("zoom.factor", 4)) : 1f;
        if (Cfg.b("zoom.smooth", true)) zoomCur += (target - zoomCur) * 0.3f; else zoomCur = target;
        if (Math.abs(zoomCur - target) < 0.005f) zoomCur = target;
        return zoomCur;
    }

    public static void look(double dx, double dy) {
        flYaw += (float) dx * 0.15f;
        flPitch = MathHelper.clamp(flPitch + (float) dy * 0.15f * (Cfg.b("freelook.invertY", false) ? -1f : 1f), -90f, 90f);
    }

    /** rainbow / fixed colour helpers for the sky */
    public static int skyRgb(String key, int def) {
        if (Cfg.b("sky.rainbow", false)) return 0xFF000000 | java.awt.Color.HSBtoRGB((System.currentTimeMillis() % 20000) / 20000f, 0.55f, 1f);
        return 0xFF000000 | Cfg.color(key, def);
    }
}
