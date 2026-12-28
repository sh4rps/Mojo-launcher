package dev.robin.client.module.utility;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import dev.robin.client.module.Setting;
import net.minecraft.client.MinecraftClient;

public class ChatCustomizerModule extends Module {
    public final Setting<Float> chatScale = add(Setting.floatRange("Chat Scale", "Chat text size", 1.0f, 0.5f, 2.0f, 0.05f));
    public final Setting<Float> chatOpacity = add(Setting.floatRange("Chat Opacity", "Chat background opacity", 1.0f, 0f, 1f, 0.05f));
    public final Setting<java.lang.Boolean> showTimestamps = add(Setting.bool("Timestamps", "Show message timestamps", false));

    private float prevScale, prevOpacity;

    public ChatCustomizerModule() { super("Chat Customizer", "Chat text size, background opacity and timestamps", Category.UTILITY); }

    @Override
    public void onEnable() {
        var o = MinecraftClient.getInstance().options;
        prevScale = o.getChatScale().getValue().floatValue();
        prevOpacity = o.getChatOpacity().getValue().floatValue();
        apply();
    }

    @Override
    public void onTick() { apply(); }

    private void apply() {
        var o = MinecraftClient.getInstance().options;
        o.getChatScale().setValue((double) chatScale.getValue());
        o.getChatOpacity().setValue((double) chatOpacity.getValue());
    }

    @Override
    public void onDisable() {
        var o = MinecraftClient.getInstance().options;
        o.getChatScale().setValue((double) prevScale);
        o.getChatOpacity().setValue((double) prevOpacity);
    }
}
