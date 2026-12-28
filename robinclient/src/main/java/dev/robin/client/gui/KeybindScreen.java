package dev.robin.client.gui;

import dev.robin.client.module.Module;
import dev.robin.client.module.ModuleManager;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class KeybindScreen extends RobinScreen {
    private final Module module;
    private boolean listening = false;

    public KeybindScreen(Module module, Screen parent) { super("Keybind", parent); this.module = module; }

    @Override
    protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float delta) {
        int cx = width / 2 - 140, cy = height / 2 - 60, cw = 280, ch = 120;
        panel(ctx, cx, cy, cw, ch);
        ctx.drawText(textRenderer, "Keybind: " + module.getName(), cx + 12, cy + 10, 0xFFFFFFFF, true);
        String current = module.getKeyCode() == -1 ? "Unbound" : InputUtil.Type.KEYSYM.createFromCode(module.getKeyCode()).getLocalizedText().getString();
        ctx.drawText(textRenderer, listening ? "Press a key..." : ("Current: " + current), cx + 12, cy + 30, 0xFFB0A8C0, false);
        button(ctx, cx + 12, cy + 50, cw - 24, 18, listening ? "Listening..." : "Click to Bind", listening, () -> listening = true);
        button(ctx, cx + 12, cy + 72, (cw - 36) / 2, 18, "Hold Mode: " + (module.isHoldMode() ? "ON" : "OFF"), module.isHoldMode(), () -> module.setHoldMode(!module.isHoldMode()));
        button(ctx, cx + 24 + (cw - 36) / 2, cy + 72, (cw - 36) / 2, 18, "Unbind", false, () -> module.setKeyCode(-1));
        button(ctx, cx + cw / 2 - 40, cy + ch - 24, 80, 18, "Back", false, () -> client.setScreen(parent));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (listening) {
            if (keyCode != GLFW.GLFW_KEY_ESCAPE) {
                ModuleManager.INSTANCE.unbindKey(keyCode);
                module.setKeyCode(keyCode);
            }
            listening = false;
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
