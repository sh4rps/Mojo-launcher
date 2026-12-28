package dev.robin.client.module.performance;

import dev.robin.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;

import java.util.List;

public class MemoryUsageModule extends HudModule {
    public MemoryUsageModule() { super("Memory Usage Display", "Show used/max JVM memory"); }

    @Override
    public List<String> getLines(MinecraftClient client) {
        Runtime r = Runtime.getRuntime();
        long used = (r.totalMemory() - r.freeMemory()) / 1024 / 1024;
        long max = r.maxMemory() / 1024 / 1024;
        return List.of("Memory: " + used + " / " + max + " MB");
    }
}
