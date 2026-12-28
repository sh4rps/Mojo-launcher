package dev.robin.client.hud;

import net.minecraft.client.gui.DrawContext;

/** Small shared drawing helpers reused by the HUD renderer and every GUI screen. */
public final class HudPaint {
    private HudPaint() {}

    /** Cheap "rounded" rectangle: a cross of two overlapping fills with the corners clipped by radius. */
    public static void roundedRect(DrawContext ctx, int x, int y, int w, int h, int radius, int color) {
        int r = Math.max(0, Math.min(radius, Math.min(w, h) / 2));
        if (r == 0) { ctx.fill(x, y, x + w, y + h, color); return; }
        ctx.fill(x + r, y, x + w - r, y + h, color);
        ctx.fill(x, y + r, x + w, y + h - r, color);
    }
}
