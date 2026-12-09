package dev.snap.mod;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.ParticlesMode;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.io.*;
import java.util.Properties;

/**
 * Snapdragonium: frame-time driven quality controller. It only changes vanilla options (render distance,
 * simulation distance, entity distance, particles), so it sits beside Sodium / Iris / Lithium without touching their code.
 * It cannot use Snapdragon-only hardware features; it just reacts to the measured FPS.
 */
public class Snapdragonium implements ClientModInitializer {
    private static final File CFG = FabricLoader.getInstance().getConfigDir().resolve("snapdragonium.properties").toFile();
    private final Properties p = new Properties();
    private int mode = 1;                 // 0 off, 1 balanced, 2 aggressive
    private int target = 100, minView = 6;
    private int userView = -1, userSim = -1, userParticles = -1; private double userEntity = -1;
    private int low, high, cooldown, ticks, level;   // level = how many steps below the user's settings
    private boolean checked;
    private String soc = "unknown";

    @Override public void onInitializeClient() {
        try (InputStream in = new FileInputStream(CFG)) { p.load(in); } catch (Exception ignored) { }
        mode = Integer.parseInt(p.getProperty("mode", "1")); target = Integer.parseInt(p.getProperty("targetFps", "100")); minView = Integer.parseInt(p.getProperty("minViewDistance", "6"));
        KeyBinding.Category cat = KeyBinding.Category.create(Identifier.of("snapdragonium", "keys"));
        KeyBinding key = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.snapdragonium.mode", GLFW.GLFW_KEY_K, cat));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            try {
                while (key.wasPressed()) { mode = (mode + 1) % 3; if (mode == 0) restore(mc); save(); say(mc, "Snapdragonium: " + new String[]{"OFF", "Balanced", "Aggressive"}[mode] + "  (target " + target + " FPS, chip: " + soc + ")"); }
                if (mc.player == null || mc.world == null || mode == 0) return;
                if (!checked) { checked = true; detect(); }
                if (userView < 0) remember(mc.options);
                if (++ticks < 20) return;       // sample once a second
                ticks = 0;
                tune(mc);
            } catch (Throwable t) { t.printStackTrace(); }
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> { try { restore(mc); } catch (Throwable ignored) { } });
    }

    private void detect() {
        try {
            String r = org.lwjgl.opengl.GL11.glGetString(org.lwjgl.opengl.GL11.GL_RENDERER);
            if (r != null) soc = r;
        } catch (Throwable ignored) { }
    }

    private void remember(GameOptions o) {
        userView = o.getViewDistance().getValue(); userSim = o.getSimulationDistance().getValue();
        userEntity = o.getEntityDistanceScaling().getValue(); userParticles = o.getParticles().getValue().ordinal();
    }

    private void tune(MinecraftClient mc) {
        int fps = mc.getCurrentFps();
        if (cooldown > 0) { cooldown--; return; }
        int dropAt = mode == 2 ? target : (int) (target * 0.9), riseAt = (int) (target * (mode == 2 ? 1.5 : 1.3));
        if (fps < dropAt) { low++; high = 0; } else if (fps > riseAt) { high++; low = 0; } else { low = high = 0; }
        if (low >= (mode == 2 ? 2 : 3) && level < 6) { level++; apply(mc.options); low = 0; cooldown = 4; }
        else if (high >= 6 && level > 0) { level--; apply(mc.options); high = 0; cooldown = 6; }
    }

    /** Level 0 = player's own settings. Each step lowers the cheapest-to-lose thing first. */
    private void apply(GameOptions o) {
        int v = userView;
        o.getParticles().setValue(level >= 1 ? ParticlesMode.DECREASED : ParticlesMode.values()[Math.max(0, Math.min(2, userParticles))]);
        o.getEntityDistanceScaling().setValue(level >= 2 ? Math.min(userEntity, level >= 4 ? 0.5 : 0.75) : userEntity);
        o.getSimulationDistance().setValue(level >= 3 ? Math.max(5, Math.min(userSim, userSim - (level - 2))) : userSim);
        int steps = Math.max(0, level - 2);
        o.getViewDistance().setValue(Math.max(Math.min(minView, v), v - steps * 2));
    }

    private void restore(MinecraftClient mc) {
        if (userView < 0) return;
        level = 0; apply(mc.options); userView = -1; low = high = 0;
    }

    private void say(MinecraftClient mc, String s) { if (mc.player != null) mc.player.sendMessage(Text.literal(s), true); }

    private void save() {
        p.setProperty("mode", String.valueOf(mode)); p.setProperty("targetFps", String.valueOf(target)); p.setProperty("minViewDistance", String.valueOf(minView));
        try (OutputStream out = new FileOutputStream(CFG)) { p.store(out, "Snapdragonium"); } catch (Exception ignored) { }
    }
}
