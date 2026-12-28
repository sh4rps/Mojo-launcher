package dev.robin.client.module.utility;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import dev.robin.client.module.Setting;
import dev.robin.client.util.GameMessageListener;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DeathScreen;

import java.util.List;

/** Sends a configurable message when a game-over condition is detected (your own death screen,
 *  or a "won the game"/victory message). Nothing automated about combat - just a chat message. */
public class AutoGGModule extends Module implements GameMessageListener {
    public final Setting<String> message = add(Setting.string("Message", "Message to send", "gg"));
    public final Setting<java.lang.Boolean> onOwnDeath = add(Setting.bool("On Your Death", "Send when your death screen shows", true));
    public final Setting<java.lang.Boolean> onVictoryMessage = add(Setting.bool("On Victory Message", "Send when a win/victory system message appears", true));
    private static final List<String> VICTORY_HINTS = List.of("has won the game", "wins the game", "victory royale");

    private boolean sentForThisScreen;

    public AutoGGModule() { super("Auto GG", "Send a configurable message when the game ends", Category.UTILITY); }

    @Override
    public void onTick() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (onOwnDeath.getValue() && client.currentScreen instanceof DeathScreen) {
            if (!sentForThisScreen) {
                send(client);
                sentForThisScreen = true;
            }
        } else {
            sentForThisScreen = false;
        }
    }

    @Override
    public void onGameMessage(String plainText) {
        if (!isEnabled() || !onVictoryMessage.getValue()) return;
        String lower = plainText.toLowerCase();
        for (String hint : VICTORY_HINTS) {
            if (lower.contains(hint)) { send(MinecraftClient.getInstance()); break; }
        }
    }

    private void send(MinecraftClient client) {
        if (client.player == null || client.getNetworkHandler() == null) return;
        client.player.networkHandler.sendChatMessage(message.getValue());
    }
}
