package dev.robin.client.gui;

import dev.robin.client.module.ModuleManager;
import dev.robin.client.module.pvp.CrosshairModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** Draws the custom crosshair (see CrosshairModule for settings) in place of the vanilla one;
 * InGameHudMixin cancels the vanilla crosshair render when "Replace Vanilla Crosshair" is on. */
public final class CrosshairRenderer {
    private CrosshairRenderer() {}

    public static void render(DrawContext ctx, MinecraftClient client) {
        CrosshairModule m = ModuleManager.INSTANCE.crosshair;
        if (m == null || !m.isEnabled()) return;
        int cx = ctx.getScaledWindowWidth() / 2;
        int cy = ctx.getScaledWindowHeight() / 2;

        int color = m.color.getValue();
        if (m.hitColorEnabled.getValue()) {
            var hit = ModuleManager.INSTANCE.find("Hit Color");
            if (hit instanceof dev.robin.client.module.pvp.HitColorModule hc && hc.getFlashAlpha() > 0) {
                color = blend(color, m.hitColor.getValue(), hc.getFlashAlpha());
            }
        }

        float size = m.size.getValue();
        float gap = m.gap.getValue();
        float thickness = Math.max(1f, m.thickness.getValue());
        if (m.dynamic.getValue() && client.player != null) {
            float cooldown = client.player.getAttackCooldownProgress(0f);
            gap += (1f - cooldown) * size * 0.6f;
        }

        if (m.outline.getValue()) drawShape(ctx, cx, cy, size + 1, gap, thickness + 2, m.shape.getValue(), 0xFF000000);
        drawShape(ctx, cx, cy, size, gap, thickness, m.shape.getValue(), color);
    }

    private static void drawShape(DrawContext ctx, int cx, int cy, float size, float gap, float thickness, String shape, int color) {
        int t = Math.round(thickness);
        int s = Math.round(size);
        int g = Math.round(gap);
        switch (shape) {
            case "Dot" -> ctx.fill(cx - t / 2, cy - t / 2, cx + t / 2 + 1, cy + t / 2 + 1, color);
            case "Circle" -> {
                int r = s;
                for (int a = 0; a < 360; a += 6) {
                    double rad = Math.toRadians(a);
                    int px = cx + (int) (Math.cos(rad) * r);
                    int py = cy + (int) (Math.sin(rad) * r);
                    ctx.fill(px, py, px + t, py + t, color);
                }
            }
            case "Square" -> ctx.drawBorder(cx - s, cy - s, s * 2, s * 2, color);
            case "Plus" -> {
                ctx.fill(cx - s, cy - t / 2, cx + s, cy + t / 2 + 1, color);
                ctx.fill(cx - t / 2, cy - s, cx + t / 2 + 1, cy + s, color);
            }
            default -> { // Classic
                ctx.fill(cx - g - s, cy - t / 2, cx - g, cy + t / 2 + 1, color);
                ctx.fill(cx + g, cy - t / 2, cx + g + s, cy + t / 2 + 1, color);
                ctx.fill(cx - t / 2, cy - g - s, cx + t / 2 + 1, cy - g, color);
                ctx.fill(cx - t / 2, cy + g, cx + t / 2 + 1, cy + g + s, color);
            }
        }
    }

    private static int blend(int a, int b, float t) {
        int aa = (a >>> 24) & 0xFF, ar = (a >>> 16) & 0xFF, ag = (a >>> 8) & 0xFF, ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF, br = (b >>> 16) & 0xFF, bg = (b >>> 8) & 0xFF, bb = b & 0xFF;
        int ra = (int) (aa + (ba - aa) * t);
        int rr = (int) (ar + (br - ar) * t);
        int rg = (int) (ag + (bg - ag) * t);
        int rb = (int) (ab + (bb - ab) * t);
        return (ra << 24) | (rr << 16) | (rg << 8) | rb;
    }
}
