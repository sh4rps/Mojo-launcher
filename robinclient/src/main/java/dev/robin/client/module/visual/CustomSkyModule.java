package dev.robin.client.module.visual;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import dev.robin.client.module.Setting;

/** Settings-only for now - sky-color render hook scoped for a follow-up build. */
public class CustomSkyModule extends Module {
    public final Setting<Integer> skyColor = add(Setting.color("Sky Color", "Override sky color", 0xFF77B5FE));
    public CustomSkyModule() { super("Custom Sky", "Override the sky color (coming in a follow-up update)", Category.VISUAL); }
}
