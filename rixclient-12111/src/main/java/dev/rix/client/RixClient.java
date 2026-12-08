package dev.rix.client;

import dev.rix.client.mixin.MinecraftClientAccessor;
import dev.rix.client.mixin.SimpleOptionAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/** Rix Client entry point. */
public class RixClient implements ClientModInitializer {
    private static double savedGamma = -1;
    private static boolean gammaApplied;

    @Override public void onInitializeClient() {
        Cfg.load();
        KeyBinding.Category cat = KeyBinding.Category.create(Identifier.of("rixclient", "controls"));
        KeyBinding menu = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.rixclient.menu", GLFW.GLFW_KEY_RIGHT_SHIFT, cat));
        KeyBinding zoom = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.rixclient.zoom", GLFW.GLFW_KEY_C, cat));
        KeyBinding free = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.rixclient.freelook", GLFW.GLFW_KEY_LEFT_ALT, cat));
        KeyBinding wpKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.rixclient.waypoint", GLFW.GLFW_KEY_B, cat));
        KeyBinding hudKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.rixclient.hudedit", GLFW.GLFW_KEY_H, cat));
        net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            try { if (world.isClient()) Hud2.onHit(player, entity); } catch (Throwable t) { t.printStackTrace(); }
            return net.minecraft.util.ActionResult.PASS;
        });

        // ---- HUD panels
        HudElementRegistry.addLast(Identifier.of("rixclient", "panels"), (ctx, tick) -> { try { Hud.render(ctx); } catch (Throwable t) { t.printStackTrace(); } });
        HudElementRegistry.replaceElement(VanillaHudElements.STATUS_EFFECTS, orig -> (ctx, tick) -> {
            if (Mods.on("potion") && Cfg.b("potion.hideVanilla", true)) return;
            orig.render(ctx, tick);
        });
        HudElementRegistry.replaceElement(VanillaHudElements.SCOREBOARD, orig -> (ctx, tick) -> {
            if (!Mods.on("scoreboard")) { orig.render(ctx, tick); return; }
            if (Cfg.b("scoreboard.hide", false)) return;
            MinecraftClient mc = MinecraftClient.getInstance();
            float s = Cfg.i("scoreboard.scale", 100) / 100f;
            int sw = mc.getWindow().getScaledWidth(), sh = mc.getWindow().getScaledHeight();
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(sw + Cfg.i("scoreboard.dx", 0), sh / 2f + Cfg.i("scoreboard.dy", 0));
            ctx.getMatrices().scale(s, s);
            ctx.getMatrices().translate(-sw, -sh / 2f);
            Hud.noBg = Cfg.b("scoreboard.nobg", false);
            try { orig.render(ctx, tick); } finally { Hud.noBg = false; ctx.getMatrices().popMatrix(); }
        });
        HudElementRegistry.replaceElement(VanillaHudElements.BOSS_BAR, orig -> (ctx, tick) -> {
            if (!Mods.on("bossbar")) { orig.render(ctx, tick); return; }
            if (Cfg.b("bossbar.hide", false)) return;
            MinecraftClient mc = MinecraftClient.getInstance();
            float s = Cfg.i("bossbar.scale", 100) / 100f;
            int sw = mc.getWindow().getScaledWidth();
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(sw / 2f + Cfg.i("bossbar.dx", 0), Cfg.i("bossbar.dy", 0));
            ctx.getMatrices().scale(s, s);
            ctx.getMatrices().translate(-sw / 2f, 0);
            try { orig.render(ctx, tick); } finally { ctx.getMatrices().popMatrix(); }
        });
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, orig -> (ctx, tick) -> {
            if (Mods.on("crosshair")) { MinecraftClient mc = MinecraftClient.getInstance(); if (!mc.options.hudHidden) Hud.crosshair(ctx, mc); return; }
            orig.render(ctx, tick);
        });
        HudElementRegistry.replaceElement(VanillaHudElements.HOTBAR, orig -> (ctx, tick) -> {
            if (!Mods.on("hotbar")) { orig.render(ctx, tick); return; }
            MinecraftClient mc = MinecraftClient.getInstance();
            float s = Cfg.i("hotbar.scale", 100) / 100f;
            int sw = mc.getWindow().getScaledWidth(), sh = mc.getWindow().getScaledHeight();
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(sw / 2f + Cfg.i("hotbar.dx", 0), sh + Cfg.i("hotbar.dy", 0));
            ctx.getMatrices().scale(s, s);
            ctx.getMatrices().translate(-sw / 2f, -sh);
            orig.render(ctx, tick);
            ctx.getMatrices().popMatrix();
        });

        // ---- ticking modules
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            try {
                SkinManager.initOnce();
                while (wpKey.wasPressed()) if (mc.currentScreen == null && mc.player != null) mc.setScreen(new WaypointScreen(null));
                while (hudKey.wasPressed()) if (mc.currentScreen == null && mc.player != null) mc.setScreen(new HudEditScreen(null));
                while (menu.wasPressed()) if (mc.currentScreen == null && mc.player != null) mc.setScreen(new MenuScreen(null));
                Cam.tick(mc, zoom, free);
                fullbright(mc);
                hitboxes(mc);
                if (mc.player != null) {
                    if (Mods.on("togglesprint") && mc.currentScreen == null && mc.options.forwardKey.isPressed() && !mc.player.isSneaking()
                            && !mc.player.isUsingItem() && !mc.player.horizontalCollision && mc.player.getHungerManager().getFoodLevel() > 6)
                        mc.player.setSprinting(true);
                    if (Mods.on("fastxp") && mc.currentScreen == null && mc.options.useKey.isPressed()
                            && (mc.player.getMainHandStack().isOf(Items.EXPERIENCE_BOTTLE) || mc.player.getOffHandStack().isOf(Items.EXPERIENCE_BOTTLE)))
                        ((MinecraftClientAccessor) mc).rixclient$setItemUseCooldown(0);
                }
                Cfg.saveIfDirty();
            } catch (Throwable t) { t.printStackTrace(); }
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> { restoreGamma(mc); Cfg.save(); });

        // ---- title screen / pause menu buttons + the turning 3D player on the title screen
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof TitleScreen) {
                Screens.getButtons(screen).add(ButtonWidget.builder(Text.literal("RixClient Mods"), b -> client.setScreen(new MenuScreen(screen))).dimensions(6, 30, 110, 20).build());
                Screens.getButtons(screen).add(ButtonWidget.builder(Text.literal("Change skin"), b -> client.setScreen(new SkinScreen(screen))).dimensions(6, 54, 110, 20).build());
                try {
                    int ph = Math.max(70, Math.min(170, h - 110)), pw = ph * 2 / 3;
                    var pl = SkinScreen.playerWidget(pw, ph);
                    pl.setPosition(Math.max(6, 61 - pw / 2), 80);
                    Screens.getButtons(screen).add(pl);
                } catch (Throwable t) { t.printStackTrace(); }
            } else if (screen instanceof GameMenuScreen) {
                Screens.getButtons(screen).add(ButtonWidget.builder(Text.literal("RixClient Mods"), b -> client.setScreen(new MenuScreen(screen))).dimensions(6, 58, 110, 20).build());
            }
            if (screen instanceof HandledScreen<?>) {
                ScreenEvents.afterRender(screen).register((s, ctx, mx, my, delta) -> {
                    var tr = client.textRenderer;
                    Text t = Text.literal("Rix Client").styled(st -> st.withColor(0x55FFFF));
                    ctx.drawTextWithShadow(tr, t, s.width - tr.getWidth(t) - 4, s.height - 12, 0xFF55FFFF);
                });
            }
        });
    }

    private static boolean hbOwned;
    private static void hitboxes(MinecraftClient mc) {
        try {
            var id = net.minecraft.client.gui.hud.debug.DebugHudEntries.ENTITY_HITBOXES;
            var prof = mc.debugHudEntryList;
            boolean want = Mods.on("hitbox") && Cfg.b("hitbox.show", true);
            boolean vis = prof.isEntryVisible(id);
            if (want && !vis) { prof.toggleVisibility(id); hbOwned = true; }
            else if (!want && vis && hbOwned) { prof.toggleVisibility(id); hbOwned = false; }
            else if (!want) hbOwned = false;
        } catch (Throwable ignored) { }
    }

    private static void fullbright(MinecraftClient mc) {
        var gamma = mc.options.getGamma();
        if (Mods.on("fullbright")) {
            if (!gammaApplied) { savedGamma = gamma.getValue(); gammaApplied = true; }
            if (gamma.getValue() < 15.0) ((SimpleOptionAccessor) (Object) gamma).rixclient$setRaw(16.0);
        } else if (gammaApplied) restoreGamma(mc);
    }

    private static void restoreGamma(MinecraftClient mc) {
        if (gammaApplied && savedGamma >= 0) ((SimpleOptionAccessor) (Object) mc.options.getGamma()).rixclient$setRaw(savedGamma);
        gammaApplied = false;
    }
}
