package dev.robin.client.module.performance;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.GraphicsMode;

/** Bundles a handful of vanilla option changes known to help FPS; restores them on disable. */
public class FpsOptimizerModule extends Module {
    private CloudRenderMode prevClouds;
    private GraphicsMode prevGraphics;
    private boolean prevVsync;
    private Runnable restoreParticles;

    public FpsOptimizerModule() { super("FPS Optimizer", "Turns off clouds, fancy graphics and some particles for more FPS", Category.PERFORMANCE); }

    @Override
    public void onEnable() {
        var o = MinecraftClient.getInstance().options;
        prevClouds = o.getCloudRenderMode().getValue();
        prevGraphics = o.getGraphicsMode().getValue();
        prevVsync = o.getEnableVsync().getValue();
        o.getCloudRenderMode().setValue(CloudRenderMode.OFF);
        o.getGraphicsMode().setValue(GraphicsMode.FAST);
        o.getEnableVsync().setValue(false);

        // avoid depending on the exact particle-mode enum type name/version - just remember how to put it back
        var particlesOpt = o.getParticles();
        var prevParticleValue = particlesOpt.getValue();
        var values = prevParticleValue.getClass().getEnumConstants();
        particlesOpt.setValue(values[values.length - 1]); // last entry is the lowest setting (…, Decreased, Minimal)
        restoreParticles = () -> particlesOpt.setValue(prevParticleValue);
    }

    @Override
    public void onDisable() {
        if (prevClouds == null) return;
        var o = MinecraftClient.getInstance().options;
        o.getCloudRenderMode().setValue(prevClouds);
        o.getGraphicsMode().setValue(prevGraphics);
        o.getEnableVsync().setValue(prevVsync);
        if (restoreParticles != null) restoreParticles.run();
    }
}
