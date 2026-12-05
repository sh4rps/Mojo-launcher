package dev.robin.client;

import dev.robin.client.blur.MotionBlurMod;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Motion blur HUD settings. */
public class MotionScreen extends Screen {
    private final Screen parent;
    public MotionScreen(Screen parent) { super(Text.literal("Motion blur")); this.parent = parent; }

    @Override protected void init() {
        int w = Math.min(220, width - 30), x = width / 2 - w / 2;
        addDrawableChild(ButtonWidget.builder(Text.literal("Motion blur: " + (MotionBlurMod.isEnabled() ? "ON" : "OFF")),
                b -> { MotionBlurMod.setEnabled(!MotionBlurMod.isEnabled()); clearAndInit(); }).dimensions(x, 40, w, 20).build());
        addDrawableChild(new Slide(x, 64, w, "Strength", 5, 95, MotionBlurMod.getStrength(), "%", MotionBlurMod::setStrength));
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close()).dimensions(width / 2 - 50, height - 26, 100, 20).build());
    }

    @Override public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 16, 0xFF55FFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Higher = longer trails. B key also toggles it in game."), width / 2, 92, 0xFFAAAAAA);
    }

    @Override public boolean shouldPause() { return false; }
    @Override public void close() { client.setScreen(parent); }
}
