package dev.robin.client.module.performance;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import net.minecraft.client.MinecraftClient;

/** Convenience bundle: fast graphics + a slightly lower simulation distance for smoother chunk loading. */
public class ChunkRenderOptimizationModule extends Module {
    private int prevSimDistance;

    public ChunkRenderOptimizationModule() { super("Chunk Render Optimization", "Lower simulation distance a little for smoother chunk loading", Category.PERFORMANCE); }

    @Override
    public void onEnable() {
        var o = MinecraftClient.getInstance().options;
        prevSimDistance = o.getSimulationDistance().getValue();
        o.getSimulationDistance().setValue(Math.max(5, prevSimDistance - 2));
    }

    @Override
    public void onDisable() {
        MinecraftClient.getInstance().options.getSimulationDistance().setValue(prevSimDistance);
    }
}
