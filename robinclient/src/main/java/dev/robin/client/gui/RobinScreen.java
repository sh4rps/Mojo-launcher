package dev.robin.client.gui;

import dev.robin.client.hud.HudPaint;
import dev.robin.client.module.ModuleManager;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/** Shared chrome for every Robin Client screen: theme-colored background (+ optional blur), and the
 * ClickRegion button system. */
public abstract class RobinScreen extends Screen {
    protected final List<ClickRegion> regions = new ArrayList<>();
    protected final Screen parent;

    protected RobinScreen(String title, Screen parent) {
        super(Text.literal(title));
        this.parent = parent;
    }

    protected ThemeModule theme() { return ModuleManager.INSTANCE.theme; }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        regions.clear();
        int a = theme().blur.getValue() ? (int) (theme().blurIntensity.getValue() * 200) : 90;
        ctx.fill(0, 0, width, height, (a << 24));
        drawContent(ctx, mouseX, mouseY, delta);
    }

    protected abstract void drawContent(DrawContext ctx, int mouseX, int mouseY, float delta);

    protected void panel(DrawContext ctx, int x, int y, int w, int h) {
        HudPaint.roundedRect(ctx, x, y, w, h, theme().radius(), theme().primary());
    }

    protected void card(DrawContext ctx, int x, int y, int w, int h, boolean highlighted) {
        HudPaint.roundedRect(ctx, x, y, w, h, theme().radius(), highlighted ? theme().accent() : theme().background());
    }

    protected void button(DrawContext ctx, int x, int y, int w, int h, String label, boolean active, Runnable action) {
        int bg = active ? theme().accent() : theme().background();
        HudPaint.roundedRect(ctx, x, y, w, h, Math.min(theme().radius(), h / 2), bg);
        int tw = textRenderer.getWidth(label);
        ctx.drawText(textRenderer, label, x + (w - tw) / 2, y + (h - textRenderer.fontHeight) / 2, 0xFFFFFFFF, true);
        regions.add(new ClickRegion(x, y, w, h, action));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (int i = regions.size() - 1; i >= 0; i--) {
            ClickRegion r = regions.get(i);
            if (r.hit(mouseX, mouseY)) { r.action().run(); return true; }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean shouldPause() { return false; }
}
