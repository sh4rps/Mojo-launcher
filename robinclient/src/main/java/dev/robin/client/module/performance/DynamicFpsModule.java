package dev.robin.client.module.performance;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import dev.robin.client.module.Setting;
import net.minecraft.client.MinecraftClient;

/** Lowers the FPS cap while the game window is unfocused, raises it back when focused. */
public class DynamicFpsModule extends Module {
    public final Setting<Integer> unfocusedFps = add(Setting.intRange("Unfocused FPS Cap", "FPS cap while the window is not focused", 15, 5, 60));
    private int prevCap = -1;
    private boolean wasFocused = true;

    public DynamicFpsModule() { super("Dynamic FPS", "Lower the FPS cap when the window loses focus", Category.PERFORMANCE); }

    @Override
    public void onTick() {
        MinecraftClient client = MinecraftClient.getInstance();
        boolean focused = client.isWindowFocused();
        if (focused == wasFocused) return;
        wasFocused = focused;
        var opt = client.options.getMaxFps();
        if (!focused) {
            prevCap = opt.getValue();
            opt.setValue(unfocusedFps.getValue());
        } else if (prevCap != -1) {
            opt.setValue(prevCap);
            prevCap = -1;
        }
    }

    @Override
    public void onDisable() {
        if (prevCap != -1) {
            MinecraftClient.getInstance().options.getMaxFps().setValue(prevCap);
            prevCap = -1;
        }
    }
}
