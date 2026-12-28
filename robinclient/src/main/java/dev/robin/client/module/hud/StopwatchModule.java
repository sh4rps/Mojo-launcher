package dev.robin.client.module.hud;

import dev.robin.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;

import java.util.List;

/** Shows elapsed time since this module was last toggled on; toggle it off/on again to reset. */
public class StopwatchModule extends HudModule {
    private long startedAt;

    public StopwatchModule() { super("Stopwatch", "Elapsed time since enabled (toggle to reset)"); }

    @Override
    public void onEnable() { startedAt = System.currentTimeMillis(); }

    @Override
    public List<String> getLines(MinecraftClient client) {
        long elapsed = (System.currentTimeMillis() - startedAt) / 1000;
        return List.of(String.format("Stopwatch: %02d:%02d", elapsed / 60, elapsed % 60));
    }
}
