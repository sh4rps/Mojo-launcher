package dev.robin.client.module.hud;

import dev.robin.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.effect.StatusEffectInstance;

import java.util.ArrayList;
import java.util.List;

public class PotionStatusModule extends HudModule {
    public PotionStatusModule() { super("Potion Status", "Show active potion effects"); }

    @Override
    public List<String> getLines(MinecraftClient client) {
        if (client.player == null) return List.of();
        List<String> lines = new ArrayList<>();
        for (StatusEffectInstance e : client.player.getStatusEffects()) {
            int seconds = e.getDuration() / 20;
            String amp = e.getAmplifier() > 0 ? " " + (e.getAmplifier() + 1) : "";
            lines.add(e.getEffectType().value().getName().getString() + amp + " (" + (seconds / 60) + ":" + String.format("%02d", seconds % 60) + ")");
        }
        if (lines.isEmpty()) return List.of();
        return lines;
    }
}
