package dev.robin.client.module.visual;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import net.minecraft.client.MinecraftClient;

/** Pushes the gamma option itself (no mixin needed) to a value past the vanilla slider's normal
 * range, which the renderer honors the same as any other gamma setting. Restores it on disable. */
public class FullbrightModule extends Module {
    private double prevGamma = 1.0;

    public FullbrightModule() { super("Fullbright", "Remove darkness by maxing out brightness", Category.VISUAL); }

    @Override
    public void onEnable() {
        var opt = MinecraftClient.getInstance().options.getGamma();
        prevGamma = opt.getValue();
        opt.setValue(100.0);
    }

    @Override
    public void onDisable() {
        MinecraftClient.getInstance().options.getGamma().setValue(prevGamma);
    }
}
