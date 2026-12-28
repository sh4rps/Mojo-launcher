package dev.robin.client.module.utility;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import dev.robin.client.module.Setting;
import net.minecraft.client.MinecraftClient;

/** Bind a key to this module (toggle mode) to send a fixed chat message each time it's pressed. */
public class QuickMessageModule extends Module {
    public final Setting<String> message = add(Setting.string("Message", "Message sent on keypress", "Hello!"));

    public QuickMessageModule() { super("Quick Message", "Bind a key to send a fixed chat message", Category.UTILITY); }

    @Override
    public void onEnable() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null) client.player.networkHandler.sendChatMessage(message.getValue());
        // this module is meant to be bound to a key in "toggle" mode: each toggle-on sends the message,
        // then we immediately flip back off so the next keypress sends it again.
        setEnabled(false);
    }
}
