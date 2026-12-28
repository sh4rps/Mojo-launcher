package dev.robin.client.module.utility;

import dev.robin.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ServerInfo;

import java.util.List;

public class ServerInfoModule extends HudModule {
    public ServerInfoModule() { super("Server Information", "Show the server address and player count"); }

    @Override
    public List<String> getLines(MinecraftClient client) {
        if (client.getCurrentServerEntry() == null || client.getNetworkHandler() == null) return List.of();
        ServerInfo info = client.getCurrentServerEntry();
        int players = client.getNetworkHandler().getPlayerList().size();
        return List.of("Server: " + info.address, "Players: " + players);
    }
}
