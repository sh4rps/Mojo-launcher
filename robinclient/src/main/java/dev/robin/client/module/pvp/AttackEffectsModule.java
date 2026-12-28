package dev.robin.client.module.pvp;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import dev.robin.client.module.Setting;
import dev.robin.client.util.AttackListener;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;

/** Spawns a small cosmetic particle burst at the target on hit - purely visual feedback. */
public class AttackEffectsModule extends Module implements AttackListener {
    public final Setting<Integer> particleCount = add(Setting.intRange("Particle Count", "How many particles per hit", 8, 1, 40));

    public AttackEffectsModule() { super("Attack Effects", "Cosmetic particle burst when you land a hit", Category.PVP); }

    @Override
    public void onAttack(PlayerEntity attacker, Entity target) {
        if (!isEnabled()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (attacker != client.player || client.world == null) return;
        int count = particleCount.getValue();
        for (int i = 0; i < count; i++) {
            client.world.addParticle(ParticleTypes.CRIT,
                    target.getX() + (client.world.random.nextDouble() - 0.5) * target.getWidth(),
                    target.getY() + target.getHeight() * 0.5 + (client.world.random.nextDouble() - 0.5) * target.getHeight(),
                    target.getZ() + (client.world.random.nextDouble() - 0.5) * target.getWidth(),
                    (client.world.random.nextDouble() - 0.5) * 0.3, 0.2, (client.world.random.nextDouble() - 0.5) * 0.3);
        }
    }
}
