package dev.robin.client.module.visual;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import dev.robin.client.module.Setting;

/** Settings-only for now - rain/snow render-cancel hook scoped for a follow-up build. */
public class CustomWeatherModule extends Module {
    public final Setting<java.lang.Boolean> forceClear = add(Setting.bool("Force Clear", "Hide rain/snow rendering client-side", false));
    public CustomWeatherModule() { super("Custom Weather", "Force clear-looking weather client-side (coming in a follow-up update)", Category.VISUAL); }
}
