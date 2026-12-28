package dev.robin.client.module.hud;

import dev.robin.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class ArmorStatusModule extends HudModule {
    public ArmorStatusModule() { super("Armor Status", "Show equipped armor durability"); }

    @Override
    public List<String> getLines(MinecraftClient client) {
        if (client.player == null) return List.of();
        List<String> lines = new ArrayList<>();
        lines.add("Armor:");
        for (ItemStack stack : client.player.getArmorItems()) {
            if (stack.isEmpty()) continue;
            int max = stack.getMaxDamage();
            int left = max > 0 ? (max - stack.getDamage()) : -1;
            String name = stack.getItem().getName().getString();
            lines.add(left >= 0 ? (name + ": " + left + "/" + max) : name);
        }
        if (lines.size() == 1) lines.add("(none)");
        return lines;
    }
}
