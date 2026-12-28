package dev.robin.client.module.utility;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import dev.robin.client.module.Setting;
import net.minecraft.client.MinecraftClient;

/** Hold-mode module (bind with Hold Mode on): divides the FOV option directly while held - no
 * mixin needed, and it only affects your own view, not anyone's hitbox/reach. */
public class ZoomModule extends Module {
    public final Setting<Float> zoomFactor = add(Setting.floatRange("Zoom Factor", "How much to zoom in while held", 4.0f, 1.5f, 10f, 0.5f));
    private int prevFov = -1;

    public ZoomModule() {
        super("Zoom", "Hold the keybind to zoom in (like a spyglass), affects your view only", Category.UTILITY);
        setHoldMode(true);
    }

    @Override
    public void onEnable() {
        var opt = MinecraftClient.getInstance().options.getFov();
        prevFov = opt.getValue();
        opt.setValue(Math.max(10, (int) (prevFov / zoomFactor.getValue())));
    }

    @Override
    public void onDisable() {
        if (prevFov != -1) MinecraftClient.getInstance().options.getFov().setValue(prevFov);
    }
}
