package dev.robin.client.module.performance;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import net.minecraft.client.MinecraftClient;

/** Lowers the item-bobbing / view-bob animation, a small but real render-cost cut. */
public class AnimationOptimizerModule extends Module {
    private boolean prevBob;

    public AnimationOptimizerModule() { super("Animation Optimizer", "Disable view-bobbing and some minor animations for FPS", Category.PERFORMANCE); }

    @Override
    public void onEnable() {
        var o = MinecraftClient.getInstance().options;
        prevBob = o.getBobView().getValue();
        o.getBobView().setValue(false);
    }

    @Override
    public void onDisable() {
        MinecraftClient.getInstance().options.getBobView().setValue(prevBob);
    }
}
