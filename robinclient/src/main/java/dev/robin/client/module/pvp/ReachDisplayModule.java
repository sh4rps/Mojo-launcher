package dev.robin.client.module.pvp;

import dev.robin.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.attribute.EntityAttributes;

import java.util.List;

/** Informational only - shows your current attack-range attribute, never modifies it. */
public class ReachDisplayModule extends HudModule {
    public ReachDisplayModule() { super("Reach Display", "Show your current attack range (informational)"); }

    @Override
    public List<String> getLines(MinecraftClient client) {
        if (client.player == null) return List.of();
        double reach = client.player.getAttributeValue(EntityAttributes.ENTITY_INTERACTION_RANGE);
        return List.of(String.format("Reach: %.2f", reach));
    }
}
