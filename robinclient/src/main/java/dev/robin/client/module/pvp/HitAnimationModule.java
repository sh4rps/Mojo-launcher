package dev.robin.client.module.pvp;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import dev.robin.client.module.Setting;

/** Settings-only for now - see CustomNametagsModule note. */
public class HitAnimationModule extends Module {
    public final Setting<Float> intensity = add(Setting.floatRange("Flash Intensity", "Hurt-flash intensity on the target", 1.0f, 0f, 2f, 0.1f));

    public HitAnimationModule() { super("Hit Animation Customizer", "Customize the hit-flash animation (coming in a follow-up update)", Category.PVP); }
}
