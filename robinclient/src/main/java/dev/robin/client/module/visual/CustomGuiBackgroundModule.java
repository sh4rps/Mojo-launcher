package dev.robin.client.module.visual;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import dev.robin.client.module.Setting;

/** Settings-only for now - menu-background override hook scoped for a follow-up build. */
public class CustomGuiBackgroundModule extends Module {
    public final Setting<Integer> color = add(Setting.color("Background Color", "Menu background tint", 0xFF101018));
    public CustomGuiBackgroundModule() { super("Custom GUI Background", "Recolor vanilla menu backgrounds (coming in a follow-up update)", Category.VISUAL); }
}
