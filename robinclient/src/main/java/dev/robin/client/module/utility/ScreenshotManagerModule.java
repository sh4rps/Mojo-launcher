package dev.robin.client.module.utility;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;

/** Bind a key to this module (toggle mode) to take a screenshot through vanilla's own screenshot
 *  system (lands in screenshots/, same as F2), then flips back off so the key works again. */
public class ScreenshotManagerModule extends Module {
    public ScreenshotManagerModule() { super("Screenshot Manager", "Bind a key to take a screenshot", Category.UTILITY); }

    @Override
    public void onEnable() {
        MinecraftClient client = MinecraftClient.getInstance();
        ScreenshotRecorder.saveScreenshot(client.runDirectory, client.getFramebuffer(),
                message -> client.execute(() -> { if (client.player != null) client.player.sendMessage(message, false); }));
        setEnabled(false);
    }
}
