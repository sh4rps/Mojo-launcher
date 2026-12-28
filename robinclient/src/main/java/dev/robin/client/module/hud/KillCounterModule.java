package dev.robin.client.module.hud;

import dev.robin.client.hud.HudModule;
import dev.robin.client.util.GameMessageListener;
import net.minecraft.client.MinecraftClient;

import java.util.List;

/**
 * Best-effort kill counter: watches the vanilla death-message feed for a message that names the
 * local player as the killer. It is a text heuristic (the client is never told "you got a kill"
 * directly), so it can occasionally miss an unusual death message - it never affects gameplay.
 */
public class KillCounterModule extends HudModule implements GameMessageListener {
    private int kills;

    public KillCounterModule() { super("Kill Counter", "Count kills credited to you this session (from death messages)"); }

    @Override
    public void onGameMessage(String plainText) {
        if (!isEnabled()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;
        String me = client.player.getGameProfile().getName();
        if (plainText.contains(me) && !plainText.startsWith(me)) {
            kills++;
        }
    }

    @Override
    public List<String> getLines(MinecraftClient client) {
        return List.of("Kills: " + kills);
    }
}
