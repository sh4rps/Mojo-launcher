package dev.robin.client.module.visual;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import dev.robin.client.module.Setting;

/** Settings-only for now - block-outline color hook scoped for a follow-up build. */
public class CustomBlockOutlineModule extends Module {
    public final Setting<Integer> color = add(Setting.color("Outline Color", "Block breaking outline color", 0xFF000000));
    public CustomBlockOutlineModule() { super("Custom Block Outline", "Recolor the block-breaking outline (coming in a follow-up update)", Category.VISUAL); }
}
