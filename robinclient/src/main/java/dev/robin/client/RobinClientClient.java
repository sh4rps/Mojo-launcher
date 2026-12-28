package dev.robin.client;

import dev.robin.client.config.RobinConfig;
import dev.robin.client.gui.ClickGuiScreen;
import dev.robin.client.gui.CrosshairRenderer;
import dev.robin.client.module.Module;
import dev.robin.client.module.ModuleManager;
import dev.robin.client.module.pvp.HitColorModule;
import dev.robin.client.util.AttackListener;
import dev.robin.client.util.GameMessageListener;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import org.lwjgl.glfw.GLFW;

@Environment(EnvType.CLIENT)
public class RobinClientClient implements ClientModInitializer {
    private KeyBinding openGuiKey;

    @Override
    public void onInitializeClient() {
        ModuleManager.INSTANCE.getAll(); // force class init before config load
        RobinConfig.INSTANCE.init();

        openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.robinclient.clickgui", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "key.categories.robinclient"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openGuiKey.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new ClickGuiScreen());
            }
            if (client.currentScreen == null) {
                ModuleManager.INSTANCE.tickKeybinds(client);
            }
        });

        HudRenderCallback.EVENT.register((ctx, tickCounter) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player == null) return;
            HitColorModule hitColor = findHitColor();
            if (hitColor != null && hitColor.isEnabled() && hitColor.getFlashAlpha() > 0) {
                int a = (int) (hitColor.getFlashAlpha() * ((hitColor.getColorArgb() >>> 24) & 0xFF));
                int rgb = hitColor.getColorArgb() & 0x00FFFFFF;
                ctx.fill(0, 0, ctx.getScaledWindowWidth(), ctx.getScaledWindowHeight(), (a << 24) | rgb);
            }
            CrosshairRenderer.render(ctx, client);
            for (Module m : ModuleManager.INSTANCE.getAll()) {
                if (m.isEnabled() && m instanceof dev.robin.client.hud.HudModule hm) {
                    hm.render(ctx, client);
                }
            }
        });

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            for (Module m : ModuleManager.INSTANCE.getAll()) {
                if (m instanceof AttackListener al) al.onAttack(player, entity);
            }
            return ActionResult.PASS;
        });

        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            if (!overlay) dispatchMessage(message);
            return true;
        });
    }

    private void dispatchMessage(Text message) {
        String plain = message.getString();
        for (Module m : ModuleManager.INSTANCE.getAll()) {
            if (m instanceof GameMessageListener gl) gl.onGameMessage(plain);
        }
    }

    private HitColorModule findHitColor() {
        Module m = ModuleManager.INSTANCE.find("Hit Color");
        return m instanceof HitColorModule h ? h : null;
    }
}
