package dev.robin.client.module.hud;

import dev.robin.client.hud.HudModule;
import net.minecraft.client.MinecraftClient;

import java.util.List;

public class SpeedDisplayModule extends HudModule {
    private double lastX, lastY, lastZ;
    private boolean has;

    public SpeedDisplayModule() { super("Speed Display", "Show current movement speed"); }

    @Override
    public void onTick() {
        if (MinecraftClient.getInstance().player == null) return;
        var p = MinecraftClient.getInstance().player;
        if (has) {
            double dx = p.getX() - lastX, dz = p.getZ() - lastZ;
            speed = Math.sqrt(dx * dx + dz * dz) * 20.0;
        }
        lastX = p.getX(); lastY = p.getY(); lastZ = p.getZ();
        has = true;
    }

    private double speed;

    @Override
    public List<String> getLines(MinecraftClient client) {
        return List.of(String.format("Speed: %.2f b/s", speed));
    }
}
