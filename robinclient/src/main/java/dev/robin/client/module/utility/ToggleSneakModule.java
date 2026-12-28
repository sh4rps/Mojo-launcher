package dev.robin.client.module.utility;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import net.minecraft.client.MinecraftClient;

/** While enabled, keeps the player sneaking without holding the key down. */
public class ToggleSneakModule extends Module {
    public ToggleSneakModule() { super("Toggle Sneak", "Stay sneaking without holding the key", Category.UTILITY); }

    @Override
    public void onEnable() {
        var player = MinecraftClient.getInstance().player;
        if (player != null) player.setSneaking(true);
    }

    @Override
    public void onDisable() {
        var player = MinecraftClient.getInstance().player;
        if (player != null) player.setSneaking(false);
    }
}
