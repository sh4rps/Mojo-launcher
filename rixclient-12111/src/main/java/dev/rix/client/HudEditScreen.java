package dev.rix.client;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Drag the HUD panels with finger/mouse. Tap a panel, then use - / + to resize it. */
public class HudEditScreen extends Screen {
    private final Screen parent; private String sel, drag; private double offX, offY;

    public HudEditScreen(Screen parent) { super(Text.literal("Edit HUD")); this.parent = parent; }

    @Override protected void init() {
        Hud.preview = true;
        int by = height - 26;
        addDrawableChild(ButtonWidget.builder(Text.literal("On/Off"), b -> { if (sel != null && Mods.get(sel) != null) Mods.get(sel).setOn(!Mods.get(sel).on()); }).dimensions(width / 2 - 250, by - 24, 60, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Settings"), b -> { if (sel != null && Mods.get(sel) != null) client.setScreen(new ModScreen(this, Mods.get(sel))); }).dimensions(width / 2 - 186, by - 24, 60, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Layouts"), b -> client.setScreen(new LayoutScreen(this))).dimensions(width / 2 - 122, by - 24, 60, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Waypoints"), b -> client.setScreen(new WaypointScreen(this))).dimensions(width / 2 - 58, by - 24, 70, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("-"), b -> rescale(-10)).dimensions(width / 2 - 140, by, 30, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("+"), b -> rescale(10)).dimensions(width / 2 - 106, by, 30, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Reset panel"), b -> { if (sel != null) { Cfg.set("hud." + sel + ".scale", 100); Cfg.set("hud." + sel + ".x", Hud.defX(sel)); Cfg.set("hud." + sel + ".y", Hud.defY(sel)); Cfg.save(); } })
                .dimensions(width / 2 - 70, by, 90, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close()).dimensions(width / 2 + 26, by, 80, 20).build());
    }

    private void rescale(int d) {
        if (sel == null) return;
        Cfg.set("hud." + sel + ".scale", Math.max(40, Math.min(250, Hud.scale(sel) + d))); Cfg.save();
    }

    @Override public void renderBackground(DrawContext ctx, int mx, int my, float delta) { }

    @Override public void render(DrawContext ctx, int mx, int my, float delta) {
        for (var e : Hud.RECTS.entrySet()) {
            int[] r = e.getValue();
            int col = e.getKey().equals(sel) ? 0xFF55FFFF : 0x80FFFFFF;
            ctx.fill(r[0] - 1, r[1] - 1, r[0] + r[2] + 1, r[1], col); ctx.fill(r[0] - 1, r[1] + r[3], r[0] + r[2] + 1, r[1] + r[3] + 1, col);
            ctx.fill(r[0] - 1, r[1], r[0], r[1] + r[3], col); ctx.fill(r[0] + r[2], r[1], r[0] + r[2] + 1, r[1] + r[3], col);
            ctx.drawTextWithShadow(textRenderer, Hud.nameOf(e.getKey()), r[0], Math.max(0, r[1] - 10), col);
        }
        super.render(ctx, mx, my, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Drag a panel to move it. Tap it, then - / + to resize."), width / 2, 4, 0xFFFFFFFF);
    }

    @Override public boolean mouseClicked(Click c, boolean dbl) {
        if (super.mouseClicked(c, dbl)) return true;
        for (var e : Hud.RECTS.entrySet()) {
            int[] r = e.getValue();
            if (c.x() >= r[0] && c.x() <= r[0] + r[2] && c.y() >= r[1] && c.y() <= r[1] + r[3]) {
                sel = drag = e.getKey(); offX = c.x() - r[0]; offY = c.y() - r[1]; return true;
            }
        }
        sel = null;
        return false;
    }

    @Override public boolean mouseDragged(Click c, double dx, double dy) {
        if (drag != null) {
            int[] r = Hud.RECTS.get(drag);
            if (r != null) {
                int sw = client.getWindow().getScaledWidth(), sh = client.getWindow().getScaledHeight();
                double freeW = sw - r[2], freeH = sh - r[3];
                double nx = c.x() - offX, ny = c.y() - offY;
                Cfg.set("hud." + drag + ".x", (int) Math.round(Math.max(0, Math.min(100, freeW <= 0 ? 0 : nx / freeW * 100))));
                Cfg.set("hud." + drag + ".y", (int) Math.round(Math.max(0, Math.min(100, freeH <= 0 ? 0 : ny / freeH * 100))));
                return true;
            }
        }
        return super.mouseDragged(c, dx, dy);
    }

    @Override public boolean mouseReleased(Click c) { drag = null; Cfg.save(); return super.mouseReleased(c); }
    @Override public boolean shouldPause() { return false; }
    @Override public void removed() { Hud.preview = false; Cfg.save(); }
    @Override public void close() { client.setScreen(parent); }
}
