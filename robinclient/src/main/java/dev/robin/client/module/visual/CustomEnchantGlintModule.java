package dev.robin.client.module.visual;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import dev.robin.client.module.Setting;

/** Settings-only for now - glint shader hook scoped for a follow-up build. */
public class CustomEnchantGlintModule extends Module {
    public final Setting<Integer> color = add(Setting.color("Glint Color", "Enchantment glint tint", 0xFF7B2FF7));
    public CustomEnchantGlintModule() { super("Custom Enchantment Glint", "Recolor the enchant glint (coming in a follow-up update)", Category.VISUAL); }
}
