package dev.robin.client.module.pvp;

import dev.robin.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Items;

import java.util.List;

/** Heuristic: counts how many times your offhand Totem of Undying has been consumed this session. */
public class TotemCounterModule extends HudModule {
    private int popped;
    private boolean hadTotem;

    public TotemCounterModule() { super("Totem Counter", "Count totems popped this session"); }

    @Override
    public void onEnable() { popped = 0; hadTotem = false; }

    @Override
    public void onTick() {
        var client = MinecraftClient.getInstance();
        if (client.player == null) return;
        boolean has = client.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING);
        if (hadTotem && !has && client.player.getHealth() > 0) popped++;
        hadTotem = has;
    }

    @Override
    public List<String> getLines(MinecraftClient client) {
        return List.of("Totems Used: " + popped);
    }
}
