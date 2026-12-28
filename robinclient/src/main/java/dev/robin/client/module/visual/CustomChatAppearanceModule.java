package dev.robin.client.module.visual;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import dev.robin.client.module.Setting;
import net.minecraft.client.MinecraftClient;

public class CustomChatAppearanceModule extends Module {
    public final Setting<Integer> width = add(Setting.intRange("Chat Width", "Chat box width", 320, 100, 320));
    public final Setting<Integer> lines = add(Setting.intRange("Chat Lines", "Visible chat lines", 10, 4, 20));
    private int prevWidth, prevLines;

    public CustomChatAppearanceModule() { super("Custom Chat Appearance", "Resize the chat box", Category.VISUAL); }

    @Override
    public void onEnable() {
        var o = MinecraftClient.getInstance().options;
        prevWidth = o.getChatWidth().getValue().intValue();
        prevLines = o.getChatHeightUnfocused().getValue().intValue();
        apply();
    }

    @Override
    public void onTick() { apply(); }

    private void apply() {
        var o = MinecraftClient.getInstance().options;
        o.getChatWidth().setValue((double) width.getValue());
        o.getChatHeightUnfocused().setValue(Math.min(1.0, lines.getValue() / 20.0));
    }

    @Override
    public void onDisable() {
        var o = MinecraftClient.getInstance().options;
        o.getChatWidth().setValue((double) prevWidth);
        o.getChatHeightUnfocused().setValue((double) prevLines);
    }
}
