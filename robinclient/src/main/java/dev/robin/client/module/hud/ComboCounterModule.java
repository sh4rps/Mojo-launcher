package dev.robin.client.module.hud;

import dev.robin.client.hud.HudModule;
import dev.robin.client.module.Setting;
import dev.robin.client.util.AttackListener;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;

import java.util.List;

public class ComboCounterModule extends HudModule implements AttackListener {
    public final Setting<Integer> timeoutTicks = add(Setting.intRange("Reset After (ticks)", "Combo resets if no hit lands within this many ticks", 40, 10, 200));
    private int combo;
    private int lastHitTick = Integer.MIN_VALUE;
    private int tickCounter;

    public ComboCounterModule() { super("Combo Counter", "Count consecutive hits on the same fight"); }

    @Override
    public void onTick() {
        tickCounter++;
        if (combo > 0 && tickCounter - lastHitTick > timeoutTicks.getValue()) combo = 0;
    }

    @Override
    public void onAttack(PlayerEntity attacker, Entity target) {
        if (!isEnabled()) return;
        if (attacker != MinecraftClient.getInstance().player) return;
        combo++;
        lastHitTick = tickCounter;
    }

    @Override
    public List<String> getLines(MinecraftClient client) {
        if (combo <= 0) return List.of();
        return List.of("Combo: " + combo);
    }
}
