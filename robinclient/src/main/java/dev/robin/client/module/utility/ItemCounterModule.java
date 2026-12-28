package dev.robin.client.module.utility;

import dev.robin.client.hud.HudModule;
import dev.robin.client.module.Setting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.List;

public class ItemCounterModule extends HudModule {
    public final Setting<String> itemId = add(Setting.string("Item ID", "e.g. minecraft:ender_pearl", "minecraft:ender_pearl"));

    public ItemCounterModule() { super("Item Counter", "Count a specific item across your inventory"); }

    @Override
    public List<String> getLines(MinecraftClient client) {
        if (client.player == null) return List.of();
        Identifier id = Identifier.tryParse(itemId.getValue());
        if (id == null) return List.of("Item Counter: invalid id");
        Item item = Registries.ITEM.get(id);
        int count = 0;
        for (ItemStack stack : client.player.getInventory().main) if (stack.isOf(item)) count += stack.getCount();
        for (ItemStack stack : client.player.getArmorItems()) if (stack.isOf(item)) count += stack.getCount();
        return List.of(item.getName().getString() + ": " + count);
    }
}
