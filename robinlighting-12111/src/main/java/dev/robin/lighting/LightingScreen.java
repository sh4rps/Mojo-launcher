package dev.robin.lighting;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;

public class LightingScreen extends Screen {
    private final Screen parent;
    private boolean dirty;
    public LightingScreen(Screen parent) { super(Text.literal("Robin Lighting")); this.parent = parent; }

    @Override protected void init() {
        int w = 220, x = width / 2 - w / 2, y = height / 2 - 30;
        addDrawableChild(ButtonWidget.builder(Text.literal("Fake smooth lighting: " + (Cfg.enabled ? "ON" : "OFF")), b -> {
            Cfg.enabled = !Cfg.enabled; Cfg.save(); dirty = true; clearAndInit();
        }).dimensions(x, y, w, 20).build());
        addDrawableChild(new SliderWidget(x, y + 24, w, 20, Text.literal("Shadow strength: " + Cfg.strength + "%"), Cfg.strength / 100.0) {
            @Override protected void updateMessage() { setMessage(Text.literal("Shadow strength: " + Math.round(value * 100) + "%")); }
            @Override protected void applyValue() { Cfg.strength = (int) Math.round(value * 100); dirty = true; }
        });
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close()).dimensions(x, y + 52, w, 20).build());
    }

    @Override public void render(DrawContext ctx, int mx, int my, float d) {
        super.render(ctx, mx, my, d);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, height / 2 - 48, 0xFFFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Works when vanilla Smooth Lighting is OFF"), width / 2, height / 2 + 48, 0xFFAAAAAA);
    }

    @Override public boolean shouldPause() { return false; }
    @Override public void removed() {
        Cfg.save();
        if (dirty) { try { MinecraftClient.getInstance().worldRenderer.reload(); } catch (Throwable ignored) { } }
    }
    @Override public void close() { MinecraftClient.getInstance().setScreen(parent); }
}
