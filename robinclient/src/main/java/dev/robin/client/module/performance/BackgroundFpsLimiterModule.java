package dev.robin.client.module.performance;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import dev.robin.client.module.Setting;
import net.minecraft.client.MinecraftClient;

/** Simple hard cap applied only while the window is minimized/unfocused, independent of Dynamic FPS. */
public class BackgroundFpsLimiterModule extends Module {
    public final Setting<Integer> backgroundFps = add(Setting.intRange("Background FPS", "Hard FPS cap while minimized/alt-tabbed", 5, 1, 30));
    private int prevCap = -1;

    public BackgroundFpsLimiterModule() { super("Background FPS Limiter", "Hard-cap FPS while the game is minimized/in the background", Category.PERFORMANCE); }

    @Override
    public void onTick() {
        MinecraftClient client = MinecraftClient.getInstance();
        boolean focused = client.isWindowFocused();
        var opt = client.options.getMaxFps();
        if (!focused && prevCap == -1) {
            prevCap = opt.getValue();
            opt.setValue(backgroundFps.getValue());
        } else if (focused && prevCap != -1) {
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
