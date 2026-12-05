package dev.robin.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;

import java.util.ArrayDeque;

/** Keystrokes HUD: W A S D, mouse buttons with CPS, space bar. */
public final class Keys {
    private Keys() { }

    private static final ArrayDeque<Long> LEFT = new ArrayDeque<>(), RIGHT = new ArrayDeque<>();
    private static boolean lastL, lastR;

    private static int k() { return Cfg.i("keys.size", 22); }

    public static int[] size() {
        int k = k(), g = 2;
        int w = 3 * k + 2 * g;
        int h = 2 * k + g;
        if (Cfg.b("keys.mouse", true)) h += g + k;
        if (Cfg.b("keys.space", true)) h += g + Math.max(10, k / 2);
        return new int[]{w, h};
    }

    private static int cps(ArrayDeque<Long> q) {
        long now = System.currentTimeMillis();
        while (!q.isEmpty() && now - q.peekFirst() > 1000) q.pollFirst();
        return q.size();
    }

    private static void box(DrawContext ctx, MinecraftClient mc, int x, int y, int w, int h, boolean down, String label, String sub) {
        int pressed = 0xFF000000 | Cfg.color("keys.pressed", 0xFFFFFF);
        int text = 0xFF000000 | Cfg.color("keys.text", 0xFFFFFF);
        if (Cfg.b("keys.bg", true)) ctx.fill(x, y, x + w, y + h, down ? (pressed & 0x00FFFFFF) | 0xB0000000 : 0x70000000);
        else if (down) ctx.fill(x, y, x + w, y + h, (pressed & 0x00FFFFFF) | 0x60000000);
        int col = down && Cfg.b("keys.bg", true) ? 0xFF000000 : text;
        var tr = mc.textRenderer;
        if (sub == null) ctx.drawText(tr, label, x + (w - tr.getWidth(label)) / 2, y + (h - 8) / 2, col, false);
        else {
            ctx.drawText(tr, label, x + (w - tr.getWidth(label)) / 2, y + h / 2 - 9 + 1, col, false);
            ctx.drawText(tr, sub, x + (w - tr.getWidth(sub)) / 2, y + h / 2 + 1, col, false);
        }
    }

    private static boolean down(KeyBinding b) { return b.isPressed(); }

    public static void draw(DrawContext ctx, MinecraftClient mc) {
        int k = k(), g = 2;
        boolean l = down(mc.options.attackKey), r = down(mc.options.useKey);
        if (l && !lastL) LEFT.addLast(System.currentTimeMillis());
        if (r && !lastR) RIGHT.addLast(System.currentTimeMillis());
        lastL = l; lastR = r;
        boolean p = Hud.preview;
        box(ctx, mc, k + g, 0, k, k, down(mc.options.forwardKey) || (p && false), "W", null);
        int y = k + g;
        box(ctx, mc, 0, y, k, k, down(mc.options.leftKey), "A", null);
        box(ctx, mc, k + g, y, k, k, down(mc.options.backKey), "S", null);
        box(ctx, mc, 2 * (k + g), y, k, k, down(mc.options.rightKey), "D", null);
        y += k + g;
        if (Cfg.b("keys.mouse", true)) {
            int w = (3 * k + 2 * g - g) / 2;
            boolean cps = Cfg.b("keys.cps", true);
            box(ctx, mc, 0, y, w, k, l, "LMB", cps ? cps(LEFT) + " CPS" : null);
            box(ctx, mc, w + g, y, w, k, r, "RMB", cps ? cps(RIGHT) + " CPS" : null);
            y += k + g;
        }
        if (Cfg.b("keys.space", true)) {
            int h = Math.max(10, k / 2);
            boolean s = down(mc.options.jumpKey);
            int pressed = 0xFF000000 | Cfg.color("keys.pressed", 0xFFFFFF);
            int w = 3 * k + 2 * g;
            if (Cfg.b("keys.bg", true)) ctx.fill(0, y, w, y + h, s ? (pressed & 0x00FFFFFF) | 0xB0000000 : 0x70000000);
            else if (s) ctx.fill(0, y, w, y + h, (pressed & 0x00FFFFFF) | 0x60000000);
            int col = s && Cfg.b("keys.bg", true) ? 0xFF000000 : 0xFF000000 | Cfg.color("keys.text", 0xFFFFFF);
            ctx.fill(w / 2 - 10, y + h / 2, w / 2 + 10, y + h / 2 + 1, col);
        }
    }
}
