package dev.rix.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Waypoints: saved per world / server, drawn as on-screen markers (with optional beam), a list panel and a small minimap. */
public final class Waypoints {
    private Waypoints() { }

    public static final class WP {
        public String name, dim; public int x, y, z, color; public boolean on = true;
        WP(String name, int x, int y, int z, int color, String dim) { this.name = name; this.x = x; this.y = y; this.z = z; this.color = color; this.dim = dim; }
    }

    public static final int[] COLORS = {0xFF5555, 0xFFAA00, 0xFFFF55, 0x55FF55, 0x55FFFF, 0x5555FF, 0xFF55FF, 0xFFFFFF};
    public static final List<WP> LIST = new ArrayList<>();
    private static String loadedKey = "";

    private static String worldKey(MinecraftClient mc) {
        try {
            if (mc.getCurrentServerEntry() != null) return "srv_" + mc.getCurrentServerEntry().address;
            if (mc.getServer() != null) return "sp_" + mc.getServer().getSaveProperties().getLevelName();
        } catch (Throwable ignored) { }
        return "world";
    }

    private static Path file(String key) {
        return FabricLoader.getInstance().getConfigDir().resolve("rixclient").resolve("waypoints").resolve(key.replaceAll("[^A-Za-z0-9._-]", "_") + ".txt");
    }

    /** Loads the right file when the world changes. */
    public static void sync(MinecraftClient mc) {
        String key = worldKey(mc);
        if (key.equals(loadedKey)) return;
        loadedKey = key; LIST.clear();
        try {
            Path f = file(key);
            if (Files.isRegularFile(f)) for (String line : Files.readAllLines(f, StandardCharsets.UTF_8)) {
                String[] a = line.split("\\|");
                if (a.length < 7) continue;
                WP w = new WP(a[0], Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3]), Integer.parseInt(a[4]), a[6]);
                w.on = Boolean.parseBoolean(a[5]); LIST.add(w);
            }
        } catch (Exception ignored) { }
    }

    public static void save(MinecraftClient mc) {
        try {
            Path f = file(loadedKey.isEmpty() ? worldKey(mc) : loadedKey);
            Files.createDirectories(f.getParent());
            List<String> out = new ArrayList<>();
            for (WP w : LIST) out.add(w.name.replace("|", "/") + "|" + w.x + "|" + w.y + "|" + w.z + "|" + w.color + "|" + w.on + "|" + w.dim);
            Files.write(f, out, StandardCharsets.UTF_8);
        } catch (IOException ignored) { }
    }

    private static String dim(MinecraftClient mc) { return mc.world == null ? "" : mc.world.getRegistryKey().getValue().toString(); }

    public static void add(MinecraftClient mc, String name, int color) {
        if (mc.player == null) return;
        sync(mc);
        LIST.add(new WP(name, (int) Math.floor(mc.player.getX()), (int) Math.floor(mc.player.getY()), (int) Math.floor(mc.player.getZ()), color, dim(mc)));
        save(mc);
    }

    public static void onDeath(MinecraftClient mc) {
        if (!Mods.on("waypoints") || !Cfg.b("waypoints.death", true) || mc.player == null) return;
        sync(mc);
        LIST.removeIf(w -> w.name.equals("Death"));
        LIST.add(new WP("Death", (int) Math.floor(mc.player.getX()), (int) Math.floor(mc.player.getY()), (int) Math.floor(mc.player.getZ()), 0xFF5555, dim(mc)));
        save(mc);
    }

    private static List<WP> active(MinecraftClient mc) {
        sync(mc);
        List<WP> r = new ArrayList<>();
        String d = dim(mc);
        for (WP w : LIST) if (w.on && w.dim.equals(d)) r.add(w);
        return r;
    }

    private static double dist(MinecraftClient mc, WP w) {
        double dx = w.x + 0.5 - mc.player.getX(), dy = w.y - mc.player.getY(), dz = w.z + 0.5 - mc.player.getZ();
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static String arrow(MinecraftClient mc, WP w) {
        double dx = w.x + 0.5 - mc.player.getX(), dz = w.z + 0.5 - mc.player.getZ();
        float rel = MathHelper.wrapDegrees((float) (Math.toDegrees(Math.atan2(-dx, dz))) - mc.player.getYaw());
        String[] a = {"^", "/>", ">", "\\>", "v", "<\\", "<", "<^"};
        return a[Math.floorMod(Math.round(rel / 45f), 8)];
    }

    /** Lines for the "Waypoints" list panel. */
    public static List<String> listLines(MinecraftClient mc) {
        List<String> l = new ArrayList<>();
        List<WP> a = active(mc);
        a.sort((p, q) -> Double.compare(dist(mc, p), dist(mc, q)));
        int max = Cfg.i("waypoints.max", 5);
        for (int i = 0; i < Math.min(max, a.size()); i++) {
            WP w = a.get(i);
            String t = w.name + " " + Math.round(dist(mc, w)) + "m";
            if (Cfg.b("waypoints.dir", true)) t += " " + arrow(mc, w);
            if (Cfg.b("waypoints.xyz", false)) t += " (" + w.x + "," + w.y + "," + w.z + ")";
            l.add(t);
        }
        if (l.isEmpty()) l.add(Hud.preview ? "Waypoints" : "No waypoints");
        return l;
    }

    /** Markers drawn over the world (screen space): diamond, name, distance, optional beam. */
    public static void renderMarkers(DrawContext ctx, MinecraftClient mc) {
        if (!Mods.on("waypoints") || !Cfg.b("waypoints.markers", true) || mc.player == null || mc.world == null) return;
        int sw = mc.getWindow().getScaledWidth(), sh = mc.getWindow().getScaledHeight();
        double vfov = Math.toRadians(mc.options.getFov().getValue());
        double tv = Math.tan(vfov / 2), th = tv * sw / (double) sh;
        float scale = Cfg.i("waypoints.scale", 100) / 100f;
        var tr = mc.textRenderer;
        for (WP w : active(mc)) {
            double dx = w.x + 0.5 - mc.player.getX(), dy = w.y + 0.5 - mc.player.getEyeY(), dz = w.z + 0.5 - mc.player.getZ();
            double horiz = Math.sqrt(dx * dx + dz * dz), d = Math.sqrt(dx * dx + dy * dy + dz * dz);
            float relYaw = MathHelper.wrapDegrees((float) Math.toDegrees(Math.atan2(-dx, dz)) - mc.player.getYaw());
            float relPitch = (float) (-Math.toDegrees(Math.atan2(dy, horiz)) - mc.player.getPitch());
            boolean front = Math.abs(relYaw) < 80;
            double sx = front ? sw / 2.0 + Math.tan(Math.toRadians(relYaw)) / th * sw / 2.0 : (relYaw > 0 ? sw : 0);
            double sy = Math.abs(relPitch) < 80 ? sh / 2.0 + Math.tan(Math.toRadians(relPitch)) / tv * sh / 2.0 : (relPitch > 0 ? sh : 0);
            int x = (int) Math.max(8, Math.min(sw - 8, sx)), y = (int) Math.max(8, Math.min(sh - 22, sy));
            int col = 0xFF000000 | w.color;
            if (Cfg.b("waypoints.beam", true) && front) ctx.fill(x, 0, x + 1, y, (col & 0xFFFFFF) | 0x80000000);
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(x, y);
            ctx.getMatrices().scale(scale, scale);
            ctx.fill(-3, -1, 4, 2, col); ctx.fill(-1, -3, 2, 4, col); ctx.fill(-2, -2, 3, 3, col);
            String t = w.name + " " + Math.round(d) + "m";
            ctx.drawTextWithShadow(tr, t, -tr.getWidth(t) / 2, 6, 0xFFFFFFFF);
            ctx.getMatrices().popMatrix();
        }
    }

    /** Small north-up radar with waypoint dots. */
    public static void minimap(DrawContext ctx, MinecraftClient mc, int s) {
        ctx.fill(0, 0, s, s, 0x80000000);
        ctx.fill(s / 2 - 1, s / 2 - 1, s / 2 + 2, s / 2 + 2, 0xFFFFFFFF);
        ctx.drawTextWithShadow(mc.textRenderer, "N", s / 2 - 2, 1, 0xFFFF5555);
        int range = Cfg.i("minimap.range", 100);
        for (WP w : active(mc)) {
            double dx = w.x + 0.5 - mc.player.getX(), dz = w.z + 0.5 - mc.player.getZ();
            double m = Math.max(Math.abs(dx), Math.abs(dz));
            if (m > range) { dx = dx * range / m; dz = dz * range / m; }
            int px = s / 2 + (int) Math.round(dx / range * (s / 2 - 3)), py = s / 2 + (int) Math.round(dz / range * (s / 2 - 3));
            ctx.fill(px - 2, py - 2, px + 3, py + 3, 0xFF000000 | w.color);
        }
    }
}
