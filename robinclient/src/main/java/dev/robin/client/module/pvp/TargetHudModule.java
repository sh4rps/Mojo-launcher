package dev.robin.client.module.pvp;

import dev.robin.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;

import java.util.List;

/** PvP-styled target box: name + a health bar, separate from the plain-text "Target Information" HUD module. */
public class TargetHudModule extends HudModule {
    public TargetHudModule() { super("Target HUD", "Health-bar style box for your current target"); }

    @Override
    public List<String> getLines(MinecraftClient client) {
        if (client.crosshairTarget == null || client.crosshairTarget.getType() != HitResult.Type.ENTITY) return List.of();
        EntityHitResult hit = (EntityHitResult) client.crosshairTarget;
        if (!(hit.getEntity() instanceof LivingEntity living)) return List.of();
        float pct = living.getMaxHealth() > 0 ? living.getHealth() / living.getMaxHealth() : 0f;
        int barLen = 20;
        int filled = Math.round(barLen * Math.max(0, Math.min(1, pct)));
        StringBuilder bar = new StringBuilder();
        for (int i = 0; i < barLen; i++) bar.append(i < filled ? '|' : '.');
        return List.of(living.getName().getString(), bar.toString() + String.format(" %.0f%%", pct * 100));
    }
}
