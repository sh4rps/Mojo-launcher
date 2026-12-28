package dev.robin.client.module.visual;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import dev.robin.client.module.Setting;

/** Settings-only for now - fog render hook scoped for a follow-up build. */
public class CustomFogModule extends Module {
    public final Setting<java.lang.Boolean> disableFog = add(Setting.bool("Disable Fog", "Remove distance fog", false));
    public CustomFogModule() { super("Custom Fog", "Disable or recolor fog (coming in a follow-up update)", Category.VISUAL); }
}
