package dev.robin.client.module.pvp;

import dev.robin.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;

import java.util.ArrayList;
import java.util.List;

public class ShieldStatusModule extends HudModule {
    public ShieldStatusModule() { super("Shield Status Indicator", "Show if you (and your target) are blocking"); }

    @Override
    public List<String> getLines(MinecraftClient client) {
        if (client.player == null) return List.of();
        List<String> lines = new ArrayList<>();
        lines.add("You: " + (client.player.isBlocking() ? "Blocking" : "Not blocking"));
        if (client.crosshairTarget != null && client.crosshairTarget.getType() == HitResult.Type.ENTITY) {
            EntityHitResult hit = (EntityHitResult) client.crosshairTarget;
            if (hit.getEntity() instanceof LivingEntity living) {
                lines.add("Target: " + (living.isBlocking() ? "Blocking" : "Not blocking"));
            }
        }
        return lines;
    }
}
