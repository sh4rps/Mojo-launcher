package dev.robin.client.module.hud;

import dev.robin.client.hud.HudModule;
import dev.robin.client.util.AttackListener;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;

import java.util.ArrayList;
import java.util.List;

public class SessionStatsModule extends HudModule implements AttackListener {
    private long startedAt;
    private double lastX, lastY, lastZ;
    private boolean hasLast;
    private double blocksTraveled;
    private int hits;
    private int deathsSeen;
    private boolean wasDead;

    public SessionStatsModule() { super("Session Statistics", "Playtime, distance, hits and deaths this session"); }

    @Override
    public void onEnable() {
        startedAt = System.currentTimeMillis();
        hasLast = false;
        blocksTraveled = 0; hits = 0; deathsSeen = 0;
    }

    @Override
    public void onTick() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;
        if (hasLast) {
            double dx = client.player.getX() - lastX, dy = client.player.getY() - lastY, dz = client.player.getZ() - lastZ;
            blocksTraveled += Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
        lastX = client.player.getX(); lastY = client.player.getY(); lastZ = client.player.getZ();
        hasLast = true;

        boolean dead = client.player.isDead() || client.player.getHealth() <= 0;
        if (dead && !wasDead) deathsSeen++;
        wasDead = dead;
    }

    @Override
    public void onAttack(PlayerEntity attacker, Entity target) {
        if (attacker == MinecraftClient.getInstance().player) hits++;
    }

    @Override
    public List<String> getLines(MinecraftClient client) {
        long elapsed = (System.currentTimeMillis() - startedAt) / 1000;
        List<String> lines = new ArrayList<>();
        lines.add("Session:");
        lines.add(String.format("Time: %02d:%02d", elapsed / 60, elapsed % 60));
        lines.add(String.format("Traveled: %.0f blocks", blocksTraveled));
        lines.add("Hits: " + hits);
        lines.add("Deaths: " + deathsSeen);
        return lines;
    }
}
