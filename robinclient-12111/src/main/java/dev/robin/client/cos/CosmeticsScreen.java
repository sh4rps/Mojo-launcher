package dev.robin.client.cos;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;

import java.util.function.Consumer;

/** Two columns so everything fits on a phone: left = cape / katana / Thanos gauntlet, right = flame hands. */
public class CosmeticsScreen extends Screen {
    private final Screen parent;
    private static final String[] THANOS = {"OFF", "LEFT hand", "RIGHT hand"};
    private int top;

    public CosmeticsScreen(Screen parent) { super(Text.literal("Robin Cosmetics")); this.parent = parent; }

    private static final class Slide extends SliderWidget {
        private final String name; private final int min, max; private final Consumer<Integer> set;
        Slide(int x, int y, int w, String name, int min, int max, int cur, Consumer<Integer> set) {
            super(x, y, w, 20, Text.empty(), (cur - min) / (double) (max - min));
            this.name = name; this.min = min; this.max = max; this.set = set; updateMessage();
        }
        int val() { return min + (int) Math.round(value * (max - min)); }
        @Override protected void updateMessage() { setMessage(Text.literal(name + ": " + val())); }
        @Override protected void applyValue() { set.accept(val()); }
    }

    private void btn(int x, int y, int w, String label, Runnable r) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> { r.run(); Cfg.save(); clearAndInit(); }).dimensions(x, y, w, 20).build());
    }

    @Override protected void init() {
        int cw = Math.min(200, (width - 30) / 2), gap = 10;
        int lx = width / 2 - cw - gap / 2, rx = width / 2 + gap / 2;
        top = 36;
        // ---------------- left column
        int y = top + 12;
        btn(lx, y, cw, "Cape: " + Capes.NAMES[Cfg.cape], () -> Cfg.cape = (Cfg.cape + 1) % (Capes.COUNT + 1));
        y += 22;
        btn(lx, y, cw, "Katana on back: " + (Cfg.katana ? "ON (no cape)" : "OFF"), () -> Cfg.katana = !Cfg.katana);
        y += 22;
        if (Cfg.katana) {
            btn(lx, y, cw, "Katana: " + KatanaFx.STYLES[Cfg.katanaStyle], () -> Cfg.katanaStyle = (Cfg.katanaStyle + 1) % KatanaFx.STYLES.length);
            y += 22;
            addDrawableChild(new Slide(lx, y, cw, "Katana tilt", -80, 80, Cfg.katanaTilt, v -> { Cfg.katanaTilt = v; Cfg.save(); }));
            y += 22;
        }
        y += 14;
        thanosLabelY = y - 11;
        btn(lx, y, cw, "Thanos gauntlet: " + THANOS[Cfg.thanos], () -> Cfg.thanos = (Cfg.thanos + 1) % 3);
        // ---------------- right column
        y = top + 12;
        int half = (cw - 4) / 2;
        btn(rx, y, half, "Left: " + (Cfg.fireLeft ? "ON" : "OFF"), () -> Cfg.fireLeft = !Cfg.fireLeft);
        btn(rx + half + 4, y, half, "Right: " + (Cfg.fireRight ? "ON" : "OFF"), () -> Cfg.fireRight = !Cfg.fireRight);
        y += 22;
        btn(rx, y, cw, "Flame colour: " + Fire.NAMES[Cfg.color], () -> Cfg.color = (Cfg.color + 1) % Fire.NAMES.length);
        y += 22;
        if (Cfg.color == Fire.NAMES.length - 1) {
            addDrawableChild(new Slide(rx, y, cw, "Red", 0, 255, Cfg.r, v -> { Cfg.r = v; Cfg.save(); })); y += 22;
            addDrawableChild(new Slide(rx, y, cw, "Green", 0, 255, Cfg.g, v -> { Cfg.g = v; Cfg.save(); })); y += 22;
            addDrawableChild(new Slide(rx, y, cw, "Blue", 0, 255, Cfg.b, v -> { Cfg.b = v; Cfg.save(); })); y += 22;
        }
        btn(rx, y, cw, "Extra sparks: " + (Cfg.sparks ? "ON" : "OFF"), () -> Cfg.sparks = !Cfg.sparks);
        y += 22;
        if (Cfg.sparks) {
            btn(rx, y, cw, "Sparks: " + Fire.STYLES[Cfg.style], () -> Cfg.style = (Cfg.style + 1) % Fire.STYLES.length);
            y += 22;
            addDrawableChild(new Slide(rx, y, cw, "Sparks amount", 1, 6, Cfg.amount, v -> { Cfg.amount = v; Cfg.save(); }));
        }
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close()).dimensions(width / 2 - 60, height - 26, 120, 20).build());
    }

    private int thanosLabelY;

    @Override public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        int cw = Math.min(200, (width - 30) / 2), gap = 10;
        int lx = width / 2 - cw - gap / 2, rx = width / 2 + gap / 2;
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, top - 22, 0xFFFFFFFF);
        ctx.drawTextWithShadow(textRenderer, Text.literal("Cape / back (only you see it)"), lx, top + 1, 0xFFFFAA00);
        ctx.drawTextWithShadow(textRenderer, Text.literal("Thanos gauntlet (one hand)"), lx, thanosLabelY, 0xFFFFAA00);
        ctx.drawTextWithShadow(textRenderer, Text.literal(Cfg.thanos != 0 ? "Flame hands (hidden: gauntlet is on)" : "Flame hands"), rx, top + 1, 0xFFFFAA00);
    }

    @Override public boolean shouldPause() { return false; }
    @Override public void removed() { Cfg.save(); }
    @Override public void close() { MinecraftClient.getInstance().setScreen(parent); }
}
