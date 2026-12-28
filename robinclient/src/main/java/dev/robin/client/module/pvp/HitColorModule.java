package dev.robin.client.module.pvp;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import dev.robin.client.module.Setting;
import dev.robin.client.util.AttackListener;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;

/** Briefly tints the screen edges when you land a hit - purely cosmetic feedback. */
public class HitColorModule extends Module implements AttackListener {
    public final Setting<Integer> color = add(Setting.color("Flash Color", "Screen tint color on hit", 0x40FF3333));
    public final Setting<Integer> durationTicks = add(Setting.intRange("Duration (ticks)", "How long the flash lasts", 6, 1, 40));

    private int remaining;

    public HitColorModule() { super("Hit Color", "Flash the screen a color when you land a hit", Category.PVP); }

    @Override
    public void onTick() { if (remaining > 0) remaining--; }

    @Override
    public void onAttack(PlayerEntity attacker, Entity target) {
        if (!isEnabled()) return;
        if (attacker != MinecraftClient.getInstance().player) return;
        remaining = durationTicks.getValue();
    }

    public float getFlashAlpha() {
        if (remaining <= 0) return 0f;
        return (float) remaining / Math.max(1, durationTicks.getValue());
    }

    public int getColorArgb() { return color.getValue(); }
}
