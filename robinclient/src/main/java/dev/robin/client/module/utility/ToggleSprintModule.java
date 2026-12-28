package dev.robin.client.module.utility;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;

/** While enabled, forces continuous sprint (a classic, widely-allowed QoL toggle - same effect as
 *  double-tapping forward, just held automatically). */
public class ToggleSprintModule extends Module {
    public ToggleSprintModule() { super("Toggle Sprint", "Sprint continuously while moving forward", Category.UTILITY); }

    @Override
    public void onTick() {
        var client = net.minecraft.client.MinecraftClient.getInstance();
        var player = client.player;
        if (player == null) return;
        if (client.options.forwardKey.isPressed() && !player.isSneaking()) player.setSprinting(true);
    }

    @Override
    public void onDisable() {
        var player = net.minecraft.client.MinecraftClient.getInstance().player;
        if (player != null) player.setSprinting(false);
    }
}
