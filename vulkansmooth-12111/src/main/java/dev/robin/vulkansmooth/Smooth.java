package dev.robin.vulkansmooth;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

import java.io.*;
import java.lang.management.ManagementFactory;
import java.nio.file.Path;
import java.util.Properties;

/** Vulkan Smooth: config + entry point. Level 0 = off, 1 = smooth, 2 = flat. */
public class Smooth implements ClientModInitializer {
    public static final String TAG = "[vulkansmooth] ";
    public static volatile int level = 1;
    public static volatile boolean uploadBudget = true;
    public static volatile boolean pipelineCache = true;
    static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("vulkansmooth.properties");
    public static final String[] NAMES = {"Off", "Smooth", "Flat"};

    @Override
    public void onInitializeClient() {
        load();
        log("loaded: level=" + NAMES[level] + " uploadBudget=" + uploadBudget + " pipelineCache=" + pipelineCache);
        try {
            var args = ManagementFactory.getRuntimeMXBean().getInputArguments();
            long maxMb = Runtime.getRuntime().maxMemory() >> 20;
            log("JVM max heap " + maxMb + " MB, args: " + args);
            if (maxMb < 1536) log("hint: heap under 1.5 GB causes frequent garbage collection pauses (a common stutter cause). Give the game more RAM in the launcher.");
            boolean gc = args.stream().anyMatch(a -> a.contains("UseG1GC") || a.contains("UseZGC") || a.contains("UseShenandoahGC"));
            if (!gc) log("hint: no GC choice in the JVM args. For fewer pauses try: -XX:+UseG1GC -XX:MaxGCPauseMillis=20 -XX:+ParallelRefProcEnabled and the same -Xms as -Xmx.");
        } catch (Throwable ignored) { }
        KeyMapping key = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.vulkansmooth.cycle", GLFW.GLFW_KEY_LEFT_BRACKET,
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath("vulkansmooth", "controls"))));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (key.consumeClick()) {
                level = (level + 1) % 3; save();
                if (mc.player != null) mc.player.displayClientMessage(Component.literal("Vulkan Smooth: " + NAMES[level]), true);
            }
        });
    }

    public static void log(String s) { System.out.println(TAG + s); }

    static void load() {
        try (InputStream in = new FileInputStream(FILE.toFile())) {
            Properties p = new Properties(); p.load(in);
            level = Math.max(0, Math.min(2, Integer.parseInt(p.getProperty("level", "1").trim())));
            uploadBudget = Boolean.parseBoolean(p.getProperty("uploadBudget", "true"));
            pipelineCache = Boolean.parseBoolean(p.getProperty("pipelineCache", "true"));
        } catch (Exception ignored) { save(); }
    }

    static void save() {
        try (OutputStream out = new FileOutputStream(FILE.toFile())) {
            Properties p = new Properties();
            p.setProperty("level", "" + level);
            p.setProperty("uploadBudget", "" + uploadBudget);
            p.setProperty("pipelineCache", "" + pipelineCache);
            p.store(out, "Vulkan Smooth. level: 0 off, 1 smooth, 2 flat");
        } catch (Exception ignored) { }
    }
}
