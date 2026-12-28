package dev.robin.client.module.hud;

import dev.robin.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;

import java.util.List;

public class TargetInfoModule extends HudModule {
    public TargetInfoModule() { super("Target Information", "Show info about what you're looking at"); }

    @Override
    public List<String> getLines(MinecraftClient client) {
        if (client.crosshairTarget == null || client.crosshairTarget.getType() != HitResult.Type.ENTITY) return List.of();
        EntityHitResult hit = (EntityHitResult) client.crosshairTarget;
        if (!(hit.getEntity() instanceof LivingEntity living)) return List.of();
        double dist = client.player != null ? client.player.distanceTo(living) : 0;
        return List.of(
                "Target: " + living.getName().getString(),
                String.format("Health: %.1f / %.1f", living.getHealth(), living.getMaxHealth()),
                String.format("Distance: %.1fm", dist)
        );
    }
}
