package dev.robin.fbtouch;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public class FbTouch implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        KeyMapping key = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.flashbacktouch.open", GLFW.GLFW_KEY_K, KeyMapping.Category.register(net.minecraft.resources.Identifier.fromNamespaceAndPath("flashbacktouch", "controls"))));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (key.consumeClick()) {
                if (mc.screen == null || mc.screen instanceof PanelScreen) {
                    if (mc.screen == null) mc.setScreen(new PanelScreen(null));
                }
            }
        });
        // Buttons on the pause menu and title screen (big, touch friendly)
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (screen instanceof PauseScreen) {
                Screens.getWidgets(screen).add(Button.builder(Component.literal("Flashback"), b -> mc.setScreen(new PanelScreen(screen)))
                        .bounds(screen.width - 106, 6, 100, 20).build());
            } else if (screen instanceof TitleScreen) {
                Screens.getWidgets(screen).add(Button.builder(Component.literal("Replays"), b -> mc.setScreen(new ReplayListScreen(screen)))
                        .bounds(screen.width - 106, 6, 100, 20).build());
            }
        });
    }
}
