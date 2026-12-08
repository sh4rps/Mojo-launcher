package dev.rix.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.*;

/** The movable HUD panels. Each panel is positioned in percent of the free screen space, so it fits every screen size. */
public final class Hud {
    private Hud() { }

    public static boolean preview;       // true while the HUD editor is open
    public static boolean debugFlag;
    public static boolean noBg;          // true while the scoreboard draws, to hide its background
    public static long debugAt;          // time the vanilla F3 screen was last suppressed (set by the mixin)
    private static final String[] BASE = {"armor", "potion", "fps", "fastxp", "togglesprint", "minidebug", "keys", "skin3d"};
    public static final String[] DRAWN;
    static { List<String> l = new ArrayList<>(Arrays.asList(BASE)); l.addAll(Arrays.asList(Hud2.IDS)); DRAWN = l.toArray(new String[0]); }
    public static final Map<String, int[]> RECTS = new HashMap<>();   // last drawn screen rect {x,y,w,h}

    private static final Map<String, int[]> DEF = new HashMap<>();
    static {
        DEF.put("armor", new int[]{1, 45}); DEF.put("potion", new int[]{1, 12}); DEF.put("fps", new int[]{1, 1});
        DEF.put("fastxp", new int[]{99, 60}); DEF.put("togglesprint", new int[]{1, 90}); DEF.put("minidebug", new int[]{1, 1}); DEF.put("keys", new int[]{99, 85}); DEF.put("skin3d", new int[]{99, 45});
    }

    public static String nameOf(String id) {
        Mods.Mod m = Mods.get(id);
        return m != null ? m.name : id;
    }

    private static int[] dd(String id) { int[] d = DEF.get(id); return d != null ? d : Hud2.def(id); }
    public static int defX(String id) { return dd(id)[0]; }
    public static int defY(String id) { return dd(id)[1]; }
    public static int px(String id) { return Cfg.i("hud." + id + ".x", dd(id)[0]); }
    public static int py(String id) { return Cfg.i("hud." + id + ".y", dd(id)[1]); }
    public static int scale(String id) { return Cfg.i("hud." + id + ".scale", 100); }

    // ---- fps counter (our own, so it works with any renderer)
    private static long fpsT = System.nanoTime();
    private static int fpsN, fps = 0;
    public static int fps() { return fps; }
    private static void tickFps() {
        fpsN++;
        long now = System.nanoTime();
        if (now - fpsT >= 500_000_000L) { fps = Math.round(fpsN * 1e9f / (now - fpsT)); fpsN = 0; fpsT = now; }
    }

    private static boolean isOn(String id) {
        if (id.equals("minidebug")) return System.currentTimeMillis() - debugAt < 250 && Mods.on("minidebug");
        if (!Mods.on(id)) return false;
        if (id.equals("togglesprint")) return Cfg.b("togglesprint.hud", true);
        if (id.equals("fastxp")) return Cfg.b("fastxp.hud", true);
        return true;
    }

    public static void render(DrawContext ctx) {
        tickFps();
        MinecraftClient mc = MinecraftClient.getInstance();
        try { Hud2.track(mc); } catch (Throwable t) { t.printStackTrace(); }
        if (mc.player == null || mc.world == null) { debugFlag = false; return; }
        if (mc.options.hudHidden && !preview) { debugFlag = false; return; }
        for (String id : DRAWN) {
            boolean on = isOn(id);
            if (!on && !preview) continue;
            int[] size = size(id, mc);
            if (size == null) { if (!preview) continue; size = new int[]{60, 14}; }
            draw(ctx, mc, id, size, on);
        }
        if (!mc.options.hudHidden) { try { Waypoints.renderMarkers(ctx, mc); } catch (Throwable t) { t.printStackTrace(); } }
        debugFlag = false;
    }

    private static void draw(DrawContext ctx, MinecraftClient mc, String id, int[] size, boolean on) {
        float s = scale(id) / 100f;
        int sw = mc.getWindow().getScaledWidth(), sh = mc.getWindow().getScaledHeight();
        float x = (sw - size[0] * s) * px(id) / 100f, y = (sh - size[1] * s) * py(id) / 100f;
        RECTS.put(id, new int[]{Math.round(x), Math.round(y), Math.round(size[0] * s), Math.round(size[1] * s)});
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(x, y);
        ctx.getMatrices().scale(s, s);
        try {
            if (on) body(ctx, mc, id);
            else { ctx.fill(0, 0, size[0], size[1], 0x40000000); ctx.drawTextWithShadow(mc.textRenderer, nameOf(id), 2, 3, 0xFF888888); }
        } catch (Throwable t) { t.printStackTrace(); }
        ctx.getMatrices().popMatrix();
    }

    // ------------------------------------------------------------------ sizes
    private static int[] size(String id, MinecraftClient mc) {
        TextRenderer tr = mc.textRenderer;
        switch (id) {
            case "armor": {
                int n = armorItems(mc.player).size();
                if (n == 0) return preview ? new int[]{64, 72} : null;
                return new int[]{Cfg.b("armor.numbers", true) ? 64 : 22, n * 18};
            }
            case "potion": {
                List<StatusEffectInstance> l = new ArrayList<>(mc.player.getStatusEffects());
                if (l.isEmpty()) return preview ? new int[]{90, 40} : null;
                int w = 80;
                for (StatusEffectInstance e : l) w = Math.max(w, 22 + tr.getWidth(effectName(e)) + 6);
                return new int[]{w, l.size() * 20};
            }
            case "fps": { String t = fpsText(mc); return new int[]{tr.getWidth(t) + 8, 14}; }
            case "fastxp": return new int[]{48, 20};
            case "togglesprint": return new int[]{tr.getWidth(sprintText(mc)) + 8, 14};
            case "minidebug": {
                List<String> l = debugLines(mc);
                int w = 40;
                for (String s : l) w = Math.max(w, tr.getWidth(s));
                return new int[]{w + 8, l.size() * 11 + 4};
            }
            case "keys": return Keys.size();
            case "skin3d": return new int[]{Cfg.i("skin3d.w", 50), Cfg.i("skin3d.w", 50) * 2};
            default: return Hud2.size(id, mc);
        }
    }

    // ------------------------------------------------------------------ bodies
    private static void body(DrawContext ctx, MinecraftClient mc, String id) {
        TextRenderer tr = mc.textRenderer;
        switch (id) {
            case "armor": armor(ctx, mc); break;
            case "potion": potions(ctx, mc); break;
            case "fps": {
                String t = fpsText(mc);
                if (Cfg.b("fps.bg", true)) ctx.fill(0, 0, tr.getWidth(t) + 8, 14, 0x70000000);
                ctx.drawTextWithShadow(tr, t, 4, 3, 0xFF000000 | Cfg.color("fps.color", 0xFFFFFF));
                break;
            }
            case "fastxp": {
                int n = countXp(mc);
                ctx.fill(0, 0, 48, 20, 0x70000000);
                ctx.drawItem(new ItemStack(Items.EXPERIENCE_BOTTLE), 1, 2);
                ctx.drawTextWithShadow(tr, "x" + n, 20, 6, n > 0 ? 0xFF55FF55 : 0xFFFF5555);
                break;
            }
            case "togglesprint": {
                String t = sprintText(mc);
                ctx.fill(0, 0, tr.getWidth(t) + 8, 14, 0x70000000);
                ctx.drawTextWithShadow(tr, t, 4, 3, 0xFFFFFFFF);
                break;
            }
            case "minidebug": {
                List<String> l = debugLines(mc);
                int w = 40;
                for (String s : l) w = Math.max(w, tr.getWidth(s));
                ctx.fill(0, 0, w + 8, l.size() * 11 + 4, 0x80000000);
                int y = 3;
                for (String s : l) { ctx.drawTextWithShadow(tr, s, 4, y, 0xFFFFFFFF); y += 11; }
                break;
            }
            case "keys": Keys.draw(ctx, mc); break;
            case "skin3d": {
                int w = Cfg.i("skin3d.w", 50), h = w * 2;
                if (Cfg.b("skin3d.bg", false)) ctx.fill(0, 0, w, h, 0x50000000);
                int cx = w / 2 + Cfg.i("skin3d.turn", 0);
                int cy = Cfg.b("skin3d.look", true) ? h / 3 - Math.round(mc.player.getPitch() * 0.6f) : h / 3;
                net.minecraft.client.gui.screen.ingame.InventoryScreen.drawEntity(ctx, 0, 0, w, h, w * 2 / 5, 0.0625f, cx + 0f, cy + 0f, mc.player);
                break;
            }
            default: Hud2.body(ctx, mc, id); break;
        }
    }

    private static String fpsText(MinecraftClient mc) {
        String t = fps + " FPS";
        if (Cfg.b("fps.ping", true)) {
            try {
                PlayerListEntry e = mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
                if (e != null) t += "  " + e.getLatency() + " ms";
            } catch (Throwable ignored) { }
        }
        if (Cfg.b("fps.coords", false) && mc.player != null) t += "  " + (int) mc.player.getX() + " " + (int) mc.player.getY() + " " + (int) mc.player.getZ();
        return t;
    }

    private static String sprintText(MinecraftClient mc) {
        return preview || (mc.player != null && mc.player.isSprinting()) ? "[Sprinting (toggled)]" : "[Sprint: toggled]";
    }

    private static int countXp(MinecraftClient mc) {
        int n = 0;
        for (int i = 0; i < mc.player.getInventory().size(); i++) {
            ItemStack s = mc.player.getInventory().getStack(i);
            if (s.isOf(Items.EXPERIENCE_BOTTLE)) n += s.getCount();
        }
        return n;
    }

    private static List<String> debugLines(MinecraftClient mc) {
        List<String> l = new ArrayList<>();
        PlayerEntity p = mc.player;
        if (Cfg.b("minidebug.fps", true)) l.add(fps + " FPS");
        if (Cfg.b("minidebug.xyz", true)) l.add(String.format("XYZ %.1f / %.1f / %.1f", p.getX(), p.getY(), p.getZ()));
        if (Cfg.b("minidebug.facing", true)) l.add("Facing " + p.getHorizontalFacing().asString() + "  (" + String.format("%.0f", net.minecraft.util.math.MathHelper.wrapDegrees(p.getYaw())) + ")");
        if (Cfg.b("minidebug.biome", true)) {
            try { l.add("Biome " + mc.world.getBiome(p.getBlockPos()).getIdAsString().replace("minecraft:", "")); } catch (Throwable ignored) { }
        }
        if (Cfg.b("minidebug.light", false)) {
            try { BlockPos bp = p.getBlockPos(); l.add("Light " + mc.world.getLightLevel(bp)); } catch (Throwable ignored) { }
        }
        if (l.isEmpty()) l.add("(nothing selected)");
        return l;
    }

    // ------------------------------------------------------------------ potion HUD
    private static String roman(int n) {
        String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return n >= 0 && n < r.length ? r[n] : "" + n;
    }

    private static String time(StatusEffectInstance e) {
        if (e.isInfinite()) return "**:**";
        int s = e.getDuration() / 20;
        return (s / 60) + ":" + String.format("%02d", s % 60);
    }

    private static Text effectName(StatusEffectInstance e) {
        Text n = e.getEffectType().value().getName();
        return e.getAmplifier() > 0 ? Text.empty().append(n).append(" " + roman(e.getAmplifier() + 1)) : n;
    }

    private static void potions(DrawContext ctx, MinecraftClient mc) {
        List<StatusEffectInstance> list = new ArrayList<>(mc.player.getStatusEffects());
        if (list.isEmpty() && preview) {
            list.add(new StatusEffectInstance(StatusEffects.SPEED, 1800, 1));
            list.add(new StatusEffectInstance(StatusEffects.STRENGTH, 600, 0));
        }
        if (list.isEmpty()) return;
        list.sort(Comparator.comparingInt(StatusEffectInstance::getDuration).reversed());
        TextRenderer tr = mc.textRenderer;
        int w = 80;
        for (StatusEffectInstance e : list) w = Math.max(w, 22 + tr.getWidth(effectName(e)) + 6);
        boolean bg = Cfg.b("potion.bg", true);
        int y = 0;
        for (StatusEffectInstance e : list) {
            if (bg) ctx.fill(0, y, w, y + 18, 0x70000000);
            ctx.fill(0, y, 2, y + 18, e.getEffectType().value().isBeneficial() ? 0xFF55FF55 : 0xFFFF5555);
            ctx.drawGuiTexture(RenderPipelines.GUI_TEXTURED, InGameHud.getEffectTexture(e.getEffectType()), 4, y + 1, 16, 16);
            ctx.drawTextWithShadow(tr, effectName(e), 24, y + 1, 0xFFFFFFFF);
            boolean low = !e.isInfinite() && e.getDuration() < 200;
            int col = low && (mc.player.age / 5) % 2 == 0 ? 0xFFFF5555 : low ? 0xFFFFAA00 : 0xFFAAAAAA;
            ctx.drawTextWithShadow(tr, time(e), 24, y + 9, col);
            y += 20;
        }
    }

    // ------------------------------------------------------------------ armour HUD
    private static List<ItemStack> armorItems(PlayerEntity p) {
        List<ItemStack> items = new ArrayList<>();
        items.add(p.getEquippedStack(EquipmentSlot.HEAD));
        items.add(p.getEquippedStack(EquipmentSlot.CHEST));
        items.add(p.getEquippedStack(EquipmentSlot.LEGS));
        items.add(p.getEquippedStack(EquipmentSlot.FEET));
        if (Cfg.b("armor.held", true)) { items.add(p.getMainHandStack()); items.add(p.getOffHandStack()); }
        boolean any = false;
        for (ItemStack s : items) if (!s.isEmpty()) any = true;
        return any ? items : Collections.emptyList();
    }

    private static void armor(DrawContext ctx, MinecraftClient mc) {
        List<ItemStack> items = armorItems(mc.player);
        if (items.isEmpty()) return;
        boolean nums = Cfg.b("armor.numbers", true), bg = Cfg.b("armor.bg", true);
        TextRenderer tr = mc.textRenderer;
        int w = nums ? 64 : 22, y = 0;
        for (ItemStack s : items) {
            if (!s.isEmpty()) {
                if (bg) ctx.fill(0, y, w, y + 17, 0x60000000);
                ctx.drawItem(s, 0, y);
                if (s.isDamageable()) {
                    int max = s.getMaxDamage(), left = max - s.getDamage();
                    float f = left / (float) max;
                    int col = f > 0.6f ? 0xFF55FF55 : f > 0.3f ? 0xFFFFFF55 : f > 0.15f ? 0xFFFFAA00 : 0xFFFF5555;
                    if (nums) ctx.drawTextWithShadow(tr, String.valueOf(left), 19, y + 4, col);
                    ctx.fill(0, y + 15, Math.max(1, Math.round(w * f)), y + 17, 0xFF000000 | (col & 0xFFFFFF));
                } else if (nums && s.getCount() > 1) {
                    ctx.drawTextWithShadow(tr, "x" + s.getCount(), 19, y + 4, 0xFFFFFFFF);
                }
            }
            y += 18;
        }
    }

    // ------------------------------------------------------------------ crosshair
    public static void crosshair(DrawContext ctx, MinecraftClient mc) {
        int sw = mc.getWindow().getScaledWidth(), sh = mc.getWindow().getScaledHeight();
        int cx = sw / 2 + Cfg.i("crosshair.dx", 0), cy = sh / 2 + Cfg.i("crosshair.dy", 0);
        int style = Cfg.i("crosshair.style", 0), size = Cfg.i("crosshair.size", 8), th = Cfg.i("crosshair.thick", 2), gap = Cfg.i("crosshair.gap", 3);
        int col = Cfg.b("crosshair.rainbow", false)
                ? 0xFF000000 | java.awt.Color.HSBtoRGB((System.currentTimeMillis() % 3000) / 3000f, 0.9f, 1f)
                : 0xFF000000 | Cfg.color("crosshair.color", 0x00FFFF);
        boolean outline = Cfg.b("crosshair.outline", true);
        int a = th / 2;
        if (style == 0 || style == 3) {
            bar(ctx, cx - gap - size, cy - a, size, th, col, outline);
            bar(ctx, cx + gap, cy - a, size, th, col, outline);
            bar(ctx, cx - a, cy - gap - size, th, size, col, outline);
            bar(ctx, cx - a, cy + gap, th, size, col, outline);
        }
        if (style == 1) bar(ctx, cx - a - 1, cy - a - 1, th + 2, th + 2, col, outline);
        if (style == 3) bar(ctx, cx - a, cy - a, th, th, col, outline);
        if (style == 2) {
            for (int deg = 0; deg < 360; deg += 6) {
                int x = cx + (int) Math.round(Math.cos(Math.toRadians(deg)) * size), y = cy + (int) Math.round(Math.sin(Math.toRadians(deg)) * size);
                bar(ctx, x - a, y - a, th, th, col, outline);
            }
        }
        if (style == 4) {
            int r = size;
            bar(ctx, cx - r, cy - r, 2 * r + 1, th, col, outline);
            bar(ctx, cx - r, cy + r - th + 1, 2 * r + 1, th, col, outline);
            bar(ctx, cx - r, cy - r, th, 2 * r + 1, col, outline);
            bar(ctx, cx + r - th + 1, cy - r, th, 2 * r + 1, col, outline);
        }
    }

    private static void bar(DrawContext ctx, int x, int y, int w, int h, int col, boolean outline) {
        if (outline) ctx.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF000000);
        ctx.fill(x, y, x + w, y + h, col);
    }
}
