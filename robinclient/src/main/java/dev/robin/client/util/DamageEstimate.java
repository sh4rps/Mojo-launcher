package dev.robin.client.util;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Rough, client-side-only estimate of melee damage. Vanilla does not tell the client the exact
 * damage a hit will deal, so this is informational (armor/attributes based), not an exact value -
 * every place that shows it labels it "~" to make that clear. Does not change actual combat.
 */
public final class DamageEstimate {
    private DamageEstimate() {}

    public static float estimate(PlayerEntity attacker, LivingEntity target) {
        double base = attacker.getAttributeValue(EntityAttributes.ATTACK_DAMAGE);
        double armor = target.getAttributeValue(EntityAttributes.ARMOR);
        double toughness = target.getAttributeValue(EntityAttributes.ARMOR_TOUGHNESS);
        double afterArmor = base * (1.0 - Math.min(20.0, Math.max(armor / 5.0, armor - 4.0 * base / (toughness + 8.0))) / 25.0);
        return (float) Math.max(0.0, afterArmor);
    }
}
