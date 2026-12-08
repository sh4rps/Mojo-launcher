package dev.rix.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.Entity;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;

import java.util.*;

/** The extra HUD panels: text panels with one shared style (text colour, background colour, transparency). */
public final class Hud2 {
    private Hud2() { }

    public static final String[] IDS = {"cps", "combo", "coords", "direction", "ping", "reach", "itemcount", "iteminfo", "packs", "speed",
            "saturation", "tps", "team", "tnt", "playtime", "sysres", "time", "armorbar", "attackind", "waypoints", "minimap"};
    private static final Set<String> TEXT = new HashSet<>(Arrays.asList("cps", "combo", "coords", "direction", "ping", "reach", "itemcount", "iteminfo",
            "packs", "speed", "saturation", "tps", "team", "tnt", "playtime", "sysres", "time", "waypoints"));

    public static int[] def(String id) {
        switch (id) {
            case "cps": return new int[]{1, 20}; case "combo": return new int[]{1, 26}; case "coords": return new int[]{1, 32};
            case "direction": return new int[]{50, 1}; case "ping": return new int[]{1, 38}; case "reach": return new int[]{1, 44};
            case "itemcount": return new int[]{50, 92}; case "iteminfo": return new int[]{99, 20}; case "packs": return new int[]{99, 1};
            case "speed": return new int[]{1, 50}; case "saturation": return new int[]{50, 85}; case "tps": return new int[]{1, 56};
            case "team": return new int[]{99, 30}; case "tnt": return new int[]{50, 30}; case "playtime": return new int[]{1, 62};
            case "sysres": return new int[]{1, 68}; case "time": return new int[]{1, 74}; case "armorbar": return new int[]{50, 80};
            case "attackind": return new int[]{50, 58}; case "waypoints": return new int[]{99, 10}; case "minimap": return new int[]{99, 70};
            default: return new int[]{1, 1};
        }
    }

    // ------------------------------------------------------------------ tracking (runs every frame, even when a panel is off)
    private static final ArrayDeque<Long> LEFT = new ArrayDeque<>(), RIGHT = new ArrayDeque<>();
    private static boolean lastL, lastR;
    private static int combo; private static long lastHitMs;
    private static double lastReach = -1;
    private static double speed, spX, spZ; private static long spMs;
    private static long tpsLast; private static final double[] TPS_RING = new double[3]; private static int tpsN;
    public static final long START = System.currentTimeMillis();
    private static long totalMs, lastTotalMs, lastSave;
    private static boolean wasDead;

    public static void track(MinecraftClient mc) {
        long now = System.currentTimeMillis();
        if (mc.player == null || mc.world == null) { lastTotalMs = 0; return; }
        boolean l = mc.options.attackKey.isPressed(), r = mc.options.useKey.isPressed();
        if (l && !lastL) LEFT.addLast(now);
        if (r && !lastR) RIGHT.addLast(now);
        lastL = l; lastR = r;
        if (combo > 0 && (mc.player.hurtTime > 0 || now - lastHitMs > 3000)) combo = 0;
        if (spMs == 0 || now - spMs >= 250) {
            if (spMs != 0) { double d = Math.hypot(mc.player.getX() - spX, mc.player.getZ() - spZ); speed = d > 30 ? 0 : d * 1000.0 / (now - spMs); }
            spX = mc.player.getX(); spZ = mc.player.getZ(); spMs = now;
        }
        if (lastTotalMs != 0) totalMs += Math.min(1000, now - lastTotalMs);
        lastTotalMs = now;
        if (now - lastSave > 30000) { lastSave = now; if (totalMs >= 60000) { Cfg.set("playtime.totalMin", Cfg.i("playtime.totalMin", 0) + (int) (totalMs / 60000)); totalMs %= 60000; } }
        boolean dead = mc.player.isDead() || mc.player.getHealth() <= 0;
        if (dead && !wasDead) Waypoints.onDeath(mc);
        wasDead = dead;
    }

    public static void onHit(PlayerEntity p, Entity target) {
        combo++; lastHitMs = System.currentTimeMillis();
        try {
            var eye = p.getEyePos(); var box = target.getBoundingBox();
            double dx = Math.max(Math.max(box.minX - eye.x, 0), eye.x - box.maxX);
            double dy = Math.max(Math.max(box.minY - eye.y, 0), eye.y - box.maxY);
            double dz = Math.max(Math.max(box.minZ - eye.z, 0), eye.z - box.maxZ);
            lastReach = Math.sqrt(dx * dx + dy * dy + dz * dz);
        } catch (Throwable ignored) { }
    }

    /** Called when a world-time packet arrives (the server sends one about every second). */
    public static void timePacket() {
        long now = System.nanoTime();
        if (tpsLast != 0) {
            double sec = (now - tpsLast) / 1e9;
            if (sec > 0.2 && sec < 10) { TPS_RING[tpsN++ % TPS_RING.length] = Math.min(20.0, 20.0 / sec); }
        }
        tpsLast = now;
    }

    private static String tpsText() {
        int n = Math.min(tpsN, TPS_RING.length);
        if (n == 0 || System.nanoTime() - tpsLast > 6_000_000_000L) return "TPS --";
        double s = 0; for (int i = 0; i < n; i++) s += TPS_RING[i];
        return String.format("TPS %.1f", s / n);
    }

    private static int cps(ArrayDeque<Long> q) {
        long now = System.currentTimeMillis();
        while (!q.isEmpty() && now - q.peekFirst() > 1000) q.pollFirst();
        return q.size();
    }

    // ------------------------------------------------------------------ content
    private static String cardinal(float yaw) {
        String[] n = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
        return n[Math.floorMod(Math.round(MathHelper.wrapDegrees(yaw) / 45f), 8)];
    }

    static List<String> lines(String id, MinecraftClient mc) {
        List<String> l = new ArrayList<>();
        PlayerEntity p = mc.player;
        boolean pv = Hud.preview;
        switch (id) {
            case "cps": l.add("CPS " + cps(LEFT) + " | " + cps(RIGHT)); break;
            case "combo": l.add("Combo " + combo); break;
            case "coords": l.add(String.format("XYZ %.1f / %.1f / %.1f", p.getX(), p.getY(), p.getZ())); break;
            case "direction": l.add(cardinal(p.getYaw()) + "  " + Math.round(MathHelper.wrapDegrees(p.getYaw())) + "°"); break;
            case "ping": {
                String t = "-- ms";
                try {
                    PlayerListEntry e = mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getPlayerListEntry(p.getUuid());
                    if (e != null) t = e.getLatency() + " ms";
                } catch (Throwable ignored) { }
                l.add("Ping " + t); break;
            }
            case "reach": l.add(lastReach < 0 ? "Reach --" : String.format("Reach %.2f", lastReach)); break;
            case "itemcount": {
                ItemStack h = p.getMainHandStack();
                if (h.isEmpty()) { l.add(pv ? "Item x0" : "-"); break; }
                int n = 0;
                for (int i = 0; i < p.getInventory().size(); i++) { ItemStack s = p.getInventory().getStack(i); if (ItemStack.areItemsAndComponentsEqual(s, h)) n += s.getCount(); }
                l.add(h.getName().getString() + " x" + n); break;
            }
            case "iteminfo": {
                ItemStack h = p.getMainHandStack();
                if (h.isEmpty()) { l.add(pv ? "Held item" : "Empty hand"); break; }
                l.add(h.getName().getString());
                if (h.isDamageable()) l.add("Durability " + (h.getMaxDamage() - h.getDamage()) + "/" + h.getMaxDamage());
                if (h.getCount() > 1) l.add("Count " + h.getCount());
                break;
            }
            case "packs": {
                try {
                    for (String s : mc.getResourcePackManager().getEnabledIds()) {
                        if (s.equals("vanilla") || s.equals("fabric") || s.startsWith("fabric-") || s.equals("mod_resources") || s.equals("server")) continue;
                        l.add(s.replace("file/", "").replace(".zip", ""));
                    }
                } catch (Throwable ignored) { }
                if (l.isEmpty()) l.add(pv ? "Pack display" : "No packs");
                break;
            }
            case "speed": l.add(String.format("Speed %.1f b/s", speed)); break;
            case "saturation": l.add(String.format("Food %d  Sat %.1f", p.getHungerManager().getFoodLevel(), p.getHungerManager().getSaturationLevel())); break;
            case "tps": l.add(tpsText()); break;
            case "team": {
                for (PlayerEntity o : mc.world.getPlayers()) {
                    if (o == p || !o.isTeammate(p)) continue;
                    l.add(o.getName().getString() + "  " + Math.round(o.distanceTo(p)) + "m  " + Math.round(o.getHealth()) + "hp");
                    if (l.size() >= 8) break;
                }
                if (l.isEmpty()) l.add(pv ? "Team tracker" : "No teammates");
                break;
            }
            case "tnt": {
                TntEntity best = null; double bd = 1e9;
                try {
                    for (Entity e : mc.world.getEntities()) {
                        if (e instanceof TntEntity t) { double d = t.distanceTo(p); if (d < bd) { bd = d; best = t; } }
                    }
                } catch (Throwable ignored) { }
                l.add(best == null ? (pv ? "TNT 4.0s" : "TNT -") : String.format("TNT %.1fs  %dm", best.getFuse() / 20.0, Math.round(bd)));
                break;
            }
            case "playtime": {
                long s = (System.currentTimeMillis() - START) / 1000;
                l.add(String.format("Session %d:%02d:%02d", s / 3600, s / 60 % 60, s % 60));
                if (Cfg.b("playtime.total.show", true)) { int m = Cfg.i("playtime.totalMin", 0); l.add("Total " + m / 60 + "h " + m % 60 + "m"); }
                break;
            }
            case "sysres": {
                Runtime rt = Runtime.getRuntime();
                long used = (rt.totalMemory() - rt.freeMemory()) >> 20, max = rt.maxMemory() >> 20;
                l.add("RAM " + used + "/" + max + " MB");
                l.add("CPU cores " + rt.availableProcessors() + "  FPS " + Hud.fps());
                break;
            }
            case "time": {
                l.add(new java.text.SimpleDateFormat("HH:mm:ss").format(new Date()));
                if (Cfg.b("time.world", true)) {
                    long t = mc.world.getTimeOfDay(); long tt = ((t % 24000) + 24000) % 24000; long min = ((tt * 60 / 1000) + 360) % 1440;
                    l.add(String.format("Day %d  %02d:%02d", t / 24000 + 1, min / 60, min % 60));
                }
                break;
            }
            case "waypoints": l.addAll(Waypoints.listLines(mc)); break;
            default: break;
        }
        return l;
    }

    // ------------------------------------------------------------------ size + draw
    private static int bgArgb(String id) {
        int a = Math.round(Cfg.i(id + ".alpha", 70) * 2.55f);
        return (Math.max(0, Math.min(255, a)) << 24) | Cfg.color(id + ".bgcolor", 0x000000);
    }
    private static int textArgb(String id) {
        int a = Math.max(60, Math.round(Cfg.i(id + ".alpha", 70) * 2.55f + 80));
        return (Math.min(255, a) << 24) | Cfg.color(id + ".color", 0xFFFFFF);
    }

    public static int[] size(String id, MinecraftClient mc) {
        TextRenderer tr = mc.textRenderer;
        if (id.equals("armorbar")) return new int[]{80, 12};
        if (id.equals("attackind")) return new int[]{60, 6};
        if (id.equals("minimap")) { int s = Cfg.i("minimap.size", 70); return new int[]{s, s}; }
        List<String> l = lines(id, mc);
        int w = 30;
        for (String s : l) w = Math.max(w, tr.getWidth(s));
        return new int[]{w + 8, Math.max(1, l.size()) * 11 + 4};
    }

    public static void body(DrawContext ctx, MinecraftClient mc, String id) {
        TextRenderer tr = mc.textRenderer;
        PlayerEntity p = mc.player;
        if (id.equals("armorbar")) {
            int a = p.getArmor(); float f = Math.min(1f, a / 20f);
            if (Cfg.b(id + ".bg", true)) ctx.fill(0, 0, 80, 12, bgArgb(id));
            ctx.fill(1, 8, 79, 11, 0x80000000);
            ctx.fill(1, 8, 1 + Math.round(78 * f), 11, 0xFF000000 | Cfg.color(id + ".color", 0xAAAAFF));
            ctx.drawTextWithShadow(tr, "Armor " + a + "/20", 3, 0, 0xFFFFFFFF);
            return;
        }
        if (id.equals("attackind")) {
            float f = p.getAttackCooldownProgress(0f);
            ctx.fill(0, 0, 60, 6, 0x80000000);
            ctx.fill(1, 1, 1 + Math.round(58 * f), 5, f >= 1f ? 0xFF55FF55 : 0xFF000000 | Cfg.color(id + ".color", 0xFFAA00));
            return;
        }
        if (id.equals("minimap")) { Waypoints.minimap(ctx, mc, Cfg.i("minimap.size", 70)); return; }
        List<String> l = lines(id, mc);
        int[] sz = size(id, mc);
        if (Cfg.b(id + ".bg", true)) ctx.fill(0, 0, sz[0], sz[1], bgArgb(id));
        int y = 3, col = textArgb(id);
        for (String s : l) { ctx.drawTextWithShadow(tr, s, 4, y, col); y += 11; }
    }

    public static boolean isText(String id) { return TEXT.contains(id); }
}
