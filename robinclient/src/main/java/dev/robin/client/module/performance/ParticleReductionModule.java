package dev.robin.client.module.performance;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import dev.robin.client.module.Setting;

/** Settings-only for now - the particle-spawn render hook is scoped for a follow-up build (same
 *  reasoning as the other "coming in a follow-up update" modules: keeping this first release's
 *  mixin set small and reliable). Use the vanilla Particles option (via FPS Optimizer) meanwhile. */
public class ParticleReductionModule extends Module {
    public final Setting<Integer> reductionPercent = add(Setting.intRange("Reduction %", "Percent chance to skip each new particle", 50, 0, 100));

    public ParticleReductionModule() { super("Particle Reduction", "Randomly skip a percentage of particles (coming in a follow-up update)", Category.PERFORMANCE); }
}
