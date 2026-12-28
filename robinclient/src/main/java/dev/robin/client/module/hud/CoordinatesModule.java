package dev.robin.client.module.hud;

import dev.robin.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;

import java.util.List;

public class CoordinatesModule extends HudModule {
    public CoordinatesModule() { super("Coordinates", "Show your XYZ position"); }

    @Override
    public List<String> getLines(MinecraftClient client) {
        if (client.player == null) return List.of();
        return List.of(String.format("XYZ: %.1f, %.1f, %.1f",
                client.player.getX(), client.player.getY(), client.player.getZ()));
    }
}
