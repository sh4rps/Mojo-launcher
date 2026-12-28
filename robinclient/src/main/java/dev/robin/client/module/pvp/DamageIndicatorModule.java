package dev.robin.client.module.pvp;

import dev.robin.client.hud.HudModule;
import dev.robin.client.util.AttackListener;
import dev.robin.client.util.DamageEstimate;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** Shows an estimated damage number for your last few hits. Estimated from attack/armor
 *  attributes client-side - vanilla never tells the client the exact number, so it's a "~" value. */
public class DamageIndicatorModule extends HudModule implements AttackListener {
    private static class Hit { String text; int ttl; }
    private final Deque<Hit> recent = new ArrayDeque<>();

    public DamageIndicatorModule() { super("Damage Indicator", "Show estimated damage for your recent hits"); }

    @Override
    public void onTick() {
        recent.removeIf(h -> --h.ttl <= 0);
    }

    @Override
    public void onAttack(PlayerEntity attacker, Entity target) {
        if (!isEnabled()) return;
        if (attacker != MinecraftClient.getInstance().player) return;
        if (!(target instanceof LivingEntity living)) return;
        Hit h = new Hit();
        h.text = String.format("~%.1f dmg to %s", DamageEstimate.estimate(attacker, living), target.getName().getString());
        h.ttl = 60;
        recent.addFirst(h);
        while (recent.size() > 5) recent.removeLast();
    }

    @Override
    public List<String> getLines(MinecraftClient client) {
        List<String> lines = new ArrayList<>();
        for (Hit h : recent) lines.add(h.text);
        return lines;
    }
}
