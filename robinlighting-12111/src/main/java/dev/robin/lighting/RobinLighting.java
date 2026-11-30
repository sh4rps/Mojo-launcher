package dev.robin.lighting;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class RobinLighting implements ClientModInitializer {
    @Override public void onInitializeClient() {
        Cfg.load();
        KeyBinding.Category cat = KeyBinding.Category.create(Identifier.of("robinlighting", "controls"));
        KeyBinding open = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.robinlighting.gui", GLFW.GLFW_KEY_L, cat));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            try { while (open.wasPressed()) if (mc.currentScreen == null) mc.setScreen(new LightingScreen(null)); }
            catch (Throwable t) { t.printStackTrace(); }
        });
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof GameMenuScreen)
                Screens.getButtons(screen).add(ButtonWidget.builder(Text.literal("Robin Lighting"),
                        b -> client.setScreen(new LightingScreen(screen))).dimensions(6, 56, 110, 20).build());
        });
    }
}
