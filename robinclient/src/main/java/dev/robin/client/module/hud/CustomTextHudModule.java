package dev.robin.client.module.hud;

import dev.robin.client.hud.HudModule;
import dev.robin.client.module.Setting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;

import java.util.List;

public class CustomTextHudModule extends HudModule {
    public final Setting<String> text = add(Setting.string("Text", "Custom text. Placeholders: {fps} {ping} {biome} {time} {pos}", "Robin Client - {fps} fps"));

    public CustomTextHudModule() { super("Custom Text HUD", "Your own text, with live placeholders"); }

    @Override
    public List<String> getLines(MinecraftClient client) {
        if (client.player == null) return List.of();
        String s = text.getValue();
        s = s.replace("{fps}", String.valueOf(client.getCurrentFps()));
        int ping = -1;
        if (client.getNetworkHandler() != null) {
            PlayerListEntry e = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
            if (e != null) ping = e.getLatency();
        }
        s = s.replace("{ping}", ping >= 0 ? ping + "ms" : "--");
        s = s.replace("{biome}", client.world != null
                ? client.world.getBiome(client.player.getBlockPos()).getKey().map(k -> k.getValue().getPath()).orElse("unknown")
                : "unknown");
        s = s.replace("{time}", client.world != null ? String.valueOf(client.world.getTimeOfDay() % 24000) : "0");
        s = s.replace("{pos}", String.format("%.0f, %.0f, %.0f", client.player.getX(), client.player.getY(), client.player.getZ()));
        return List.of(s.split("\n"));
    }
}
