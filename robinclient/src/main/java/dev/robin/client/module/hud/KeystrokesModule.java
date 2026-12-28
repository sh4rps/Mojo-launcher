package dev.robin.client.module.hud;

import dev.robin.client.hud.HudModule;
import dev.robin.client.hud.HudPaint;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;

import java.util.List;

public class KeystrokesModule extends HudModule {
    public KeystrokesModule() { super("Keystrokes", "Show WASD + mouse buttons"); }

    @Override
    public List<String> getLines(MinecraftClient client) { return List.of(); } // custom layout below

    @Override
    public void render(DrawContext ctx, MinecraftClient client) {
        if (client.options == null) return;
        int box = Math.round(18 * scale.getValue());
        int gap = Math.round(2 * scale.getValue());
        int px = Math.round(x.getValue() * ctx.getScaledWindowWidth());
        int py = Math.round(y.getValue() * ctx.getScaledWindowHeight());

        drawKey(ctx, client, px + box + gap, py, box, client.options.forwardKey, "W");
        drawKey(ctx, client, px, py + box + gap, box, client.options.leftKey, "A");
        drawKey(ctx, client, px + box + gap, py + box + gap, box, client.options.backKey, "S");
        drawKey(ctx, client, px + 2 * (box + gap), py + box + gap, box, client.options.rightKey, "D");
        int mouseY = py + 2 * (box + gap);
        drawKey(ctx, client, px, mouseY, box, client.options.attackKey, "LMB");
        drawKey(ctx, client, px + box + gap, mouseY, box, client.options.jumpKey, "JMP");
        drawKey(ctx, client, px + 2 * (box + gap), mouseY, box, client.options.useKey, "RMB");
    }

    private void drawKey(DrawContext ctx, MinecraftClient client, int x, int y, int size, KeyBinding bind, String label) {
        boolean down = bind.isPressed();
        int bg = down ? (background.getValue() ? (bgColor.getValue() | 0xFF000000) : 0xFF3A6CF7) : (background.getValue() ? bgColor.getValue() : 0x60101018);
        HudPaint.roundedRect(ctx, x, y, size, size, 3, bg);
        if (border.getValue()) ctx.drawBorder(x, y, size, size, borderColor.getValue());
        int tw = client.textRenderer.getWidth(label);
        ctx.drawText(client.textRenderer, label, x + (size - tw) / 2, y + (size - client.textRenderer.fontHeight) / 2, textColor.getValue(), shadow.getValue());
    }
}
