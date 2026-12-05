package dev.robin.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Any colour: RGB sliders + quick swatches. */
public class ColorScreen extends Screen {
    private static final int[] SWATCH = {0xFFFFFF, 0xAAAAAA, 0x000000, 0xFF0000, 0xFF8800, 0xFFFF00, 0x55FF55, 0x00FF88, 0x00FFFF, 0x3F76E4, 0xAA00FF, 0xFF55FF, 0x78A7FF, 0xC0D8FF, 0x8B4513, 0xFF69B4};
    private final Screen parent; private final String key, label; private final int def; private final int[] rgb = new int[3];

    public ColorScreen(Screen parent, String key, String label, int def) {
        super(Text.literal(label)); this.parent = parent; this.key = key; this.label = label; this.def = def;
        int c = Cfg.color(key, def); rgb[0] = c >> 16 & 255; rgb[1] = c >> 8 & 255; rgb[2] = c & 255;
    }

    private void put() { Cfg.set(key, (rgb[0] << 16) | (rgb[1] << 8) | rgb[2]); }

    @Override protected void init() {
        int w = Math.min(220, width - 30), x = width / 2 - w / 2, y = 34;
        String[] n = {"Red", "Green", "Blue"};
        for (int i = 0; i < 3; i++) { final int k = i; addDrawableChild(new Slide(x, y + i * 22, w, n[i], 0, 255, rgb[i], "", v -> { rgb[k] = v; put(); })); }
        int sw = (w - 3 * 4) / 4, sy = y + 3 * 22 + 30;
        for (int i = 0; i < SWATCH.length; i++) {
            final int c = SWATCH[i];
            addDrawableChild(ButtonWidget.builder(Text.literal("██").styled(s -> s.withColor(c)),
                    b -> { rgb[0] = c >> 16 & 255; rgb[1] = c >> 8 & 255; rgb[2] = c & 255; put(); clearAndInit(); })
                    .dimensions(x + (i % 4) * (sw + 4), sy + (i / 4) * 22, sw, 20).build());
        }
        int by = height - 26;
        addDrawableChild(ButtonWidget.builder(Text.literal("Default"), b -> { rgb[0] = def >> 16 & 255; rgb[1] = def >> 8 & 255; rgb[2] = def & 255; put(); clearAndInit(); }).dimensions(width / 2 - 100, by, 95, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close()).dimensions(width / 2 + 5, by, 95, 20).build());
    }

    @Override public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        int w = Math.min(220, width - 30), x = width / 2 - w / 2;
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 14, 0xFF55FFFF);
        int c = (rgb[0] << 16) | (rgb[1] << 8) | rgb[2];
        ctx.fill(x, 34 + 3 * 22 + 2, x + w, 34 + 3 * 22 + 22, 0xFF000000 | c);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(String.format("#%06X", c)), width / 2, 34 + 3 * 22 + 8, (rgb[0] + rgb[1] + rgb[2]) > 380 ? 0xFF000000 : 0xFFFFFFFF);
    }

    @Override public boolean shouldPause() { return false; }
    @Override public void removed() { Cfg.save(); }
    @Override public void close() { client.setScreen(parent); }
}
