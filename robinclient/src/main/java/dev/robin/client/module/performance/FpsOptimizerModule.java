package dev.robin.client.module.performance;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.GraphicsMode;
import net.minecraft.client.option.ParticlesMode;

/** Bundles a handful of vanilla option changes known to help FPS; restores them on disable. */
public class FpsOptimizerModule extends Module {
    private CloudRenderMode prevClouds;
    private GraphicsMode prevGraphics;
    private ParticlesMode prevParticles;
    private boolean prevVsync;

    public FpsOptimizerModule() { super("FPS Optimizer", "Turns off clouds, fancy graphics and some particles for more FPS", Category.PERFORMANCE); }

    @Override
    public void onEnable() {
        var o = MinecraftClient.getInstance().options;
        prevClouds = o.getCloudRenderMode().getValue();
        prevGraphics = o.getGraphicsMode().getValue();
        prevParticles = o.getParticles().getValue();
        prevVsync = o.getEnableVsync().getValue();
        o.getCloudRenderMode().setValue(CloudRenderMode.OFF);
        o.getGraphicsMode().setValue(GraphicsMode.FAST);
        o.getParticles().setValue(ParticlesMode.MINIMAL);
        o.getEnableVsync().setValue(false);
    }

    @Override
    public void onDisable() {
        if (prevClouds == null) return;
        var o = MinecraftClient.getInstance().options;
        o.getCloudRenderMode().setValue(prevClouds);
        o.getGraphicsMode().setValue(prevGraphics);
        o.getParticles().setValue(prevParticles);
        o.getEnableVsync().setValue(prevVsync);
    }
}
