package dev.robin.client.module.hud;

import dev.robin.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;

import java.util.List;

public class FpsCounterModule extends HudModule {
    public FpsCounterModule() { super("FPS Counter", "Show FPS on screen"); setEnabled(true); }

    @Override
    public List<String> getLines(MinecraftClient client) {
        return List.of("FPS: " + client.getCurrentFps());
    }
}
