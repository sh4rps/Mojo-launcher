package dev.robin.client.gui;

import dev.robin.client.config.RobinConfig;
import dev.robin.client.hud.HudModule;
import dev.robin.client.hud.HudPaint;
import dev.robin.client.module.Module;
import dev.robin.client.module.ModuleManager;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

import java.util.ArrayList;
import java.util.List;

/** Drag HUD elements directly on a live preview of the screen; click one to open its full settings
 * (font size/color/background/border/shadow etc, all on HudModule) via ModuleSettingsScreen. */
public class HudEditorScreen extends RobinScreen {
    private HudModule dragging;
    private int dragOffX, dragOffY;
    private HudModule selected;

    public HudEditorScreen(Screen parent) { super("HUD Editor", parent); }

    private List<HudModule> enabledHud() {
        List<HudModule> list = new ArrayList<>();
        for (Module m : ModuleManager.INSTANCE.getAll()) if (m.isEnabled() && m instanceof HudModule hm) list.add(hm);
        return list;
    }

    @Override
    protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.drawText(textRenderer, "HUD Editor - drag elements to reposition, click to edit style", 8, 8, 0xFFFFFFFF, true);
        for (HudModule hm : enabledHud()) {
            hm.render(ctx, client);
            int[] size = hm.measure(client);
            int px = Math.round(hm.x.getValue() * width);
            int py = Math.round(hm.y.getValue() * height);
            int w = Math.round(size[0] * hm.scale.getValue());
            int h = Math.round(size[1] * hm.scale.getValue());
            boolean hovered = mouseX >= px && mouseX < px + w && mouseY >= py && mouseY < py + h;
            if (hovered || hm == selected) {
                ctx.drawBorder(px - 1, py - 1, w + 2, h + 2, hm == selected ? theme().accent() : 0x80FFFFFF);
                int gx = px + w - 14, gy = py - 14;
                card(ctx, gx, gy, 14, 14, true);
                ctx.drawText(textRenderer, "\u2699", gx + 3, gy + 3, 0xFFFFFFFF, false);
                regions.add(new ClickRegion(gx, gy, 14, 14, () -> { selected = hm; client.setScreen(new ModuleSettingsScreen(hm, this)); }));
            }
        }
        button(ctx, width / 2 - 40, height - 28, 80, 18, "Back", false, () -> client.setScreen(parent));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            for (HudModule hm : enabledHud()) {
                int[] size = hm.measure(client);
                int px = Math.round(hm.x.getValue() * width);
                int py = Math.round(hm.y.getValue() * height);
                int w = Math.round(size[0] * hm.scale.getValue());
                int h = Math.round(size[1] * hm.scale.getValue());
                if (mouseX >= px && mouseX < px + w && mouseY >= py && mouseY < py + h) {
                    dragging = hm;
                    dragOffX = (int) mouseX - px;
                    dragOffY = (int) mouseY - py;
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (dragging != null) {
            float nx = (float) ((mouseX - dragOffX) / width);
            float ny = (float) ((mouseY - dragOffY) / height);
            dragging.x.setValue(Math.max(0f, Math.min(1f, nx)));
            dragging.y.setValue(Math.max(0f, Math.min(1f, ny)));
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (dragging != null) { RobinConfig.INSTANCE.autosave(); dragging = null; return true; }
        return super.mouseReleased(mouseX, mouseY, button);
    }
}
