package dev.robin.client.module.pvp;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import dev.robin.client.module.Setting;

/** Settings-only for now (see CustomNametagsModule) - per-particle-type recoloring needs a render
 *  hook scoped for a follow-up build. */
public class ParticleCustomizerModule extends Module {
    public final Setting<Integer> critColor = add(Setting.color("Critical Hit Color", "Recolor critical hit particles", 0xFFFFD700));

    public ParticleCustomizerModule() { super("Particle Customizer", "Recolor combat particles (coming in a follow-up update)", Category.PVP); }
}
