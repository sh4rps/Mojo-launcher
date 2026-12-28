package dev.robin.client.module.hud;

import dev.robin.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;

import java.util.List;

public class DirectionHudModule extends HudModule {
    private static final String[] DIRS = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};

    public DirectionHudModule() { super("Direction HUD", "Show facing direction"); }

    @Override
    public List<String> getLines(MinecraftClient client) {
        if (client.player == null) return List.of();
        float yaw = client.player.getYaw() % 360;
        if (yaw < 0) yaw += 360;
        int index = Math.round(yaw / 45f) & 7;
        return List.of(DIRS[index] + " (" + Math.round(yaw) + "\u00b0)");
    }
}
