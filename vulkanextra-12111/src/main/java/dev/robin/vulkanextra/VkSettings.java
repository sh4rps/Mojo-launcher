package dev.robin.vulkanextra;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.vulkanmod.config.api.VkModSettingsEntryBuilder;
import net.vulkanmod.config.api.VkModSettingsFactory;
import net.vulkanmod.config.api.page.VkOptionsBuilder;
import net.vulkanmod.config.gui.ModSettingsEntry;
import net.vulkanmod.config.option.SwitchOption;

/** Adds the "Vulkan Extra" entry (icon + pages) to the VulkanMod settings screen. */
public class VkSettings implements VkModSettingsFactory {
    private static SwitchOption sw(String name, String key) {
        return new SwitchOption(Component.literal(name), v -> Cfg.set(key, v), () -> Cfg.on(key));
    }

    @Override
    public ModSettingsEntry build(VkModSettingsEntryBuilder b) {
        VkOptionsBuilder ob;

        ob = b.withPage("Particles").withOptionBlock("General");
        ob.addOption(sw("All Particles", "particles"));
        ob = ob.finish().withOptionBlock("Types");
        ob.addOption(sw("Block break / crack", "p_block")).addOption(sw("Explosions", "p_explosion"))
          .addOption(sw("Smoke & clouds", "p_smoke")).addOption(sw("Fire & flames", "p_flame"))
          .addOption(sw("Rain splash", "p_rain")).addOption(sw("Water & bubbles", "p_water"))
          .addOption(sw("Drips", "p_drip")).addOption(sw("Redstone dust", "p_redstone"))
          .addOption(sw("Potion effects", "p_effect")).addOption(sw("Hit & crit", "p_crit"))
          .addOption(sw("Hearts & villagers", "p_heart")).addOption(sw("Portal & enchant", "p_portal"))
          .addOption(sw("Fireworks", "p_firework")).addOption(sw("Notes", "p_note"))
          .addOption(sw("Other particles", "p_other"));
        ob.finish().finish();

        ob = b.withPage("Animations").withOptionBlock("General");
        ob.addOption(sw("All Animations", "animations"));
        ob = ob.finish().withOptionBlock("Types");
        ob.addOption(sw("Water", "a_water")).addOption(sw("Lava & magma", "a_lava"))
          .addOption(sw("Fire", "a_fire")).addOption(sw("Portals", "a_portal"))
          .addOption(sw("Other blocks", "a_other"));
        ob.finish().finish();

        ob = b.withPage("Sky & Weather").withOptionBlock("Sky");
        ob.addOption(sw("Sun", "sun")).addOption(sw("Moon", "moon")).addOption(sw("Stars", "stars"))
          .addOption(sw("Sunrise / Sunset glow", "sunset"));
        ob = ob.finish().withOptionBlock("Weather");
        ob.addOption(sw("Rain & Snow", "weather"));
        ob.finish().finish();

        ob = b.withPage("Biome Colors").withOptionBlock("Tint");
        ob.addOption(sw("Biome grass color", "grass")).addOption(sw("Biome foliage color", "foliage"))
          .addOption(sw("Biome water color", "water"));
        ob.finish().finish();

        return b.setModName(Component.literal("Vulkan Extra"))
                .setIcon(Identifier.fromNamespaceAndPath("vulkanextra", "textures/icon.png"))
                .setOnApply(() -> {
                    Cfg.save();
                    try {
                        Minecraft mc = Minecraft.getInstance();
                        if (mc.level != null) {
                            mc.level.clearTintCaches();
                            mc.levelRenderer.allChanged();
                        }
                    } catch (Throwable ignored) { }
                })
                .build();
    }
}
