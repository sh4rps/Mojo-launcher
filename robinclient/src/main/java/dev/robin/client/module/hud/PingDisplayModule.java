package dev.robin.client.module.hud;

import dev.robin.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;

import java.util.List;

public class PingDisplayModule extends HudModule {
    public PingDisplayModule() { super("Ping Display", "Show your ping"); setEnabled(true); }

    @Override
    public List<String> getLines(MinecraftClient client) {
        if (client.player == null) return List.of();
        ClientPlayNetworkHandler h = client.getNetworkHandler();
        if (h == null) return List.of("Ping: --");
        PlayerListEntry entry = h.getPlayerListEntry(client.player.getUuid());
        int ping = entry != null ? entry.getLatency() : -1;
        return List.of("Ping: " + (ping >= 0 ? ping + "ms" : "--"));
    }
}
