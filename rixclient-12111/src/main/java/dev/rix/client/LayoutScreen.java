package dev.rix.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/** Save / load / reset whole HUD layouts (positions, sizes, on/off, colours, transparency). */
public class LayoutScreen extends Screen {
    private final Screen parent; private String msg = "";

    public LayoutScreen(Screen parent) { super(Text.literal("HUD layouts")); this.parent = parent; }

    private static boolean layoutKey(String k) {
        return k.startsWith("hud.") || k.endsWith(".on") || k.endsWith(".color") || k.endsWith(".bgcolor") || k.endsWith(".alpha") || k.endsWith(".bg");
    }

    private static void save(int slot) {
        String pre = "layout." + slot + ".";
        for (String k : new ArrayList<>(Cfg.keys())) if (k.startsWith(pre)) Cfg.remove(k);
        for (String k : new ArrayList<>(Cfg.keys())) if (!k.startsWith("layout.") && layoutKey(k)) Cfg.set(pre + k, Cfg.s(k, ""));
        Cfg.set("layout." + slot + ".exists", true); Cfg.save();
    }

    private static boolean load(int slot) {
        String pre = "layout." + slot + ".";
        if (!Cfg.b(pre + "exists", false)) return false;
        reset();
        for (String k : new ArrayList<>(Cfg.keys())) if (k.startsWith(pre) && !k.equals(pre + "exists")) Cfg.set(k.substring(pre.length()), Cfg.s(k, ""));
        Cfg.save();
        return true;
    }

    private static void reset() {
        List<String> del = new ArrayList<>();
        for (String k : Cfg.keys()) if (!k.startsWith("layout.") && layoutKey(k)) del.add(k);
        for (String k : del) Cfg.remove(k);
        Cfg.save();
    }

    @Override protected void init() {
        int w = Math.min(width - 20, 300), x = width / 2 - w / 2;
        for (int i = 1; i <= 3; i++) {
            final int slot = i; int y = 40 + (i - 1) * 24;
            addDrawableChild(ButtonWidget.builder(Text.literal("Save layout " + i), b -> { save(slot); msg = "Saved layout " + slot; }).dimensions(x, y, w / 2 - 2, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Load layout " + i), b -> { msg = load(slot) ? "Loaded layout " + slot : "Layout " + slot + " is empty"; }).dimensions(x + w / 2 + 2, y, w / 2 - 2, 20).build());
        }
        addDrawableChild(ButtonWidget.builder(Text.literal("Reset ALL HUD (positions, sizes, colours, on/off)"), b -> { reset(); msg = "HUD reset to defaults"; }).dimensions(x, 118, w, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close()).dimensions(width / 2 - 40, height - 26, 80, 20).build());
    }

    @Override public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 14, 0xFF55FFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(msg), width / 2, 146, 0xFF55FF55);
    }

    @Override public boolean shouldPause() { return false; }
    @Override public void removed() { Cfg.save(); }
    @Override public void close() { client.setScreen(parent); }
}
