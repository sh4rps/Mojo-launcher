package dev.robin.booster;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.GraphicsMode;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.ParticlesMode;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Robin Booster: preset graphics options + adaptive view distance to hold a target FPS.
 * It only changes normal Minecraft video options (restored when switched Off); it cannot raise the GPU clock.
 */
public class Booster implements ClientModInitializer {
    static final String[] NAMES = {"Off", "Balanced", "Max", "Potato"};
    //                         viewCap simCap mip  blendR entDist
    static final int[][] P = {{0, 0, 0, 0, 0}, {10, 8, 2, 1, 75}, {6, 5, 0, 0, 50}, {4, 4, 0, 0, 40}};

    static int level = 1;
    static boolean adaptive = true;
    static int target = 60;

    // user's own settings, saved when a preset is first applied
    private static boolean saved;
    private static int oView, oSim, oMip, oBlend, oMaxFps;
    private static double oEntDist;
    private static GraphicsMode oGfx; private static CloudRenderMode oCloud; private static ParticlesMode oPart;
    private static boolean oShadows, oVsync;

    private static int curView;      // view distance the controller is currently using
    private static int tick, cooldown;

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("robinbooster.properties"); }

    private static void load() {
        try (InputStream in = Files.newInputStream(file())) {
            Properties p = new Properties(); p.load(in);
            level = Math.max(0, Math.min(3, Integer.parseInt(p.getProperty("level", "1").trim())));
            adaptive = Boolean.parseBoolean(p.getProperty("adaptive", "true").trim());
            target = Math.max(20, Math.min(240, Integer.parseInt(p.getProperty("targetFps", "60").trim())));
        } catch (Exception ignored) { }
    }

    private static void save() {
        try (OutputStream out = Files.newOutputStream(file())) {
            Properties p = new Properties();
            p.setProperty("level", Integer.toString(level));
            p.setProperty("adaptive", Boolean.toString(adaptive));
            p.setProperty("targetFps", Integer.toString(target));
            p.store(out, "Robin Booster. level: 0 Off, 1 Balanced, 2 Max, 3 Potato. adaptive: lower/raise view distance to hold targetFps");
        } catch (Exception ignored) { }
    }

    private static void remember(GameOptions o) {
        if (saved) return;
        saved = true;
        oView = o.getViewDistance().getValue(); oSim = o.getSimulationDistance().getValue();
        oMip = o.getMipmapLevels().getValue(); oBlend = o.getBiomeBlendRadius().getValue();
        oMaxFps = o.getMaxFps().getValue(); oEntDist = o.getEntityDistanceScaling().getValue();
        oGfx = o.getGraphicsMode().getValue(); oCloud = o.getCloudRenderMode().getValue();
        oPart = o.getParticles().getValue(); oShadows = o.getEntityShadows().getValue();
        oVsync = o.getEnableVsync().getValue();
    }

    static void apply(MinecraftClient mc) {
        GameOptions o = mc.options;
        if (o == null) return;
        if (level == 0) {
            if (saved) {
                o.getViewDistance().setValue(oView); o.getSimulationDistance().setValue(oSim);
                o.getMipmapLevels().setValue(oMip); o.getBiomeBlendRadius().setValue(oBlend);
                o.getMaxFps().setValue(oMaxFps); o.getEntityDistanceScaling().setValue(oEntDist);
                o.getGraphicsMode().setValue(oGfx); o.getCloudRenderMode().setValue(oCloud);
                o.getParticles().setValue(oPart); o.getEntityShadows().setValue(oShadows);
                o.getEnableVsync().setValue(oVsync);
                saved = false;
            }
            return;
        }
        remember(o);
        int[] p = P[level];
        curView = Math.min(oView, p[0]);
        o.getViewDistance().setValue(curView);
        o.getSimulationDistance().setValue(Math.min(oSim, p[1]));
        o.getMipmapLevels().setValue(Math.min(oMip, p[2] == 0 ? 0 : p[2]));
        o.getBiomeBlendRadius().setValue(Math.min(oBlend, p[3]));
        o.getEntityDistanceScaling().setValue(Math.min(oEntDist, p[4] / 100.0));
        o.getGraphicsMode().setValue(GraphicsMode.FAST);
        o.getCloudRenderMode().setValue(CloudRenderMode.OFF);
        o.getEntityShadows().setValue(false);
        o.getParticles().setValue(level == 1 ? ParticlesMode.DECREASED : ParticlesMode.MINIMAL);
        o.getMaxFps().setValue(260);      // 260 = unlimited
        o.getEnableVsync().setValue(false);
    }

    /** Called every 2 s: step view distance down when below target, back up when comfortably above. */
    private static void adapt(MinecraftClient mc) {
        if (level == 0 || !adaptive || !saved || mc.world == null || mc.currentScreen != null) return;
        if (cooldown > 0) { cooldown--; return; }
        int fps = mc.getCurrentFps();
        int cap = Math.min(oView, P[level][0]);
        int min = 4;
        int v = mc.options.getViewDistance().getValue();
        if (fps < target * 0.9 && v > min) {
            mc.options.getViewDistance().setValue(v - 1); cooldown = 2;
        } else if (fps > target * 1.4 && v < cap) {
            mc.options.getViewDistance().setValue(v + 1); cooldown = 4;
        }
    }

    @Override public void onInitializeClient() {
        load();
        KeyBinding key = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.robinbooster.cycle", GLFW.GLFW_KEY_RIGHT_BRACKET, KeyBinding.Category.create(Identifier.of("robinbooster", "controls"))));
        boolean[] first = {true};
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (first[0] && mc.options != null) { first[0] = false; apply(mc); }
            while (key.wasPressed()) {
                level = (level + 1) % NAMES.length;
                apply(mc); save();
                if (mc.player != null) mc.player.sendMessage(Text.literal("Robin Booster: " + NAMES[level]
                        + (level == 0 ? " (your settings restored)" : adaptive ? " (adaptive, target " + target + " FPS)" : "")), true);
            }
            if (++tick >= 40) { tick = 0; try { adapt(mc); } catch (Throwable ignored) { } }
        });
    }
}
