package dev.robin.client.module.performance;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import dev.robin.client.module.Setting;
import net.minecraft.client.MinecraftClient;

public class CustomRenderDistanceModule extends Module {
    public final Setting<Integer> distance = add(Setting.intRange("Render Distance", "Chunk render distance", 12, 2, 32));
    private int prev = -1;

    public CustomRenderDistanceModule() { super("Custom Render Distance", "Module-controlled render distance slider", Category.PERFORMANCE); }

    @Override
    public void onEnable() {
        var opt = MinecraftClient.getInstance().options.getViewDistance();
        prev = opt.getValue();
        opt.setValue(distance.getValue());
    }

    @Override
    public void onTick() {
        MinecraftClient.getInstance().options.getViewDistance().setValue(distance.getValue());
    }

    @Override
    public void onDisable() {
        if (prev != -1) MinecraftClient.getInstance().options.getViewDistance().setValue(prev);
    }
}
