package dev.robin.client;

import java.util.*;

/** Every module: menu entry + its settings. */
public final class Mods {
    private Mods() { }

    public static final class Mod {
        public final String id, name; public final boolean defOn; public final List<Opt> opts;
        Mod(String id, String name, boolean defOn, Opt... opts) { this.id = id; this.name = name; this.defOn = defOn; this.opts = List.of(opts); }
        public boolean on() { return Cfg.b(id + ".on", defOn); }
        public void setOn(boolean v) { Cfg.set(id + ".on", v); Cfg.save(); }
    }

    public static final List<Mod> ALL = new ArrayList<>();
    private static final Map<String, Mod> BY_ID = new HashMap<>();

    private static void add(Mod m) { ALL.add(m); BY_ID.put(m.id, m); }
    public static Mod get(String id) { return BY_ID.get(id); }
    public static boolean on(String id) { Mod m = BY_ID.get(id); return m != null && m.on(); }

    static {
        add(new Mod("armor", "Armour HUD", true,
                Opt.toggle("armor.numbers", "Durability numbers", true), Opt.toggle("armor.held", "Show held items", true),
                Opt.toggle("armor.bg", "Background", true)));
        add(new Mod("potion", "Potion HUD", true,
                Opt.toggle("potion.hideVanilla", "Hide vanilla effect icons", true), Opt.toggle("potion.bg", "Background", true)));
        add(new Mod("scoreboard", "Scoreboard HUD", true,
                Opt.slider("scoreboard.scale", "Size", 30, 200, 100, "%"), Opt.toggle("scoreboard.nobg", "Hide background", false),
                Opt.slider("scoreboard.dx", "Move left/right", -300, 100, 0, ""), Opt.slider("scoreboard.dy", "Move up/down", -200, 200, 0, ""),
                Opt.toggle("scoreboard.hide", "Hide scoreboard", false)));
        add(new Mod("crosshair", "Crosshair HUD", false,
                Opt.cycle("crosshair.style", "Style", 0, "Cross", "Dot", "Circle", "Cross + dot", "Square"),
                Opt.slider("crosshair.size", "Size", 2, 30, 8, ""), Opt.slider("crosshair.thick", "Thickness", 1, 6, 2, ""),
                Opt.slider("crosshair.gap", "Gap", 0, 12, 3, ""), Opt.toggle("crosshair.outline", "Black outline", true),
                Opt.toggle("crosshair.rainbow", "Rainbow", false), Opt.color("crosshair.color", "Colour", 0x00FFFF)));
        add(new Mod("hotbar", "Hotbar HUD", true,
                Opt.slider("hotbar.scale", "Size", 50, 200, 100, "%"), Opt.slider("hotbar.dx", "Move left/right", -300, 300, 0, ""),
                Opt.slider("hotbar.dy", "Move up/down", -300, 60, 0, ""), Opt.toggle("hotbar.hideItemName", "Hide item name popup", false)));
        add(new Mod("fps", "FPS HUD", true,
                Opt.toggle("fps.ping", "Show ping", true), Opt.toggle("fps.coords", "Show XYZ", false), Opt.toggle("fps.bg", "Background", true),
                Opt.color("fps.color", "Text colour", 0xFFFFFF)));
        add(new Mod("fastxp", "Fast XP throw", false,
                Opt.toggle("fastxp.hud", "Show bottle counter", true)));
        add(new Mod("zoom", "Zoom", true,
                Opt.slider("zoom.factor", "Zoom amount", 2, 12, 4, "x"), Opt.toggle("zoom.smooth", "Smooth zoom", true),
                Opt.toggle("zoom.scroll", "Mouse wheel changes zoom", true), Opt.cycle("zoom.mode", "Key mode", 0, "Hold", "Toggle")));
        add(new Mod("blockhl", "Block highlight", false,
                Opt.color("blockhl.color", "Colour", 0x00FFFF), Opt.slider("blockhl.alpha", "Opacity", 10, 100, 100, "%"),
                Opt.slider("blockhl.width", "Line width", 1, 10, 3, ""), Opt.toggle("blockhl.rainbow", "Rainbow", false)));
        add(new Mod("togglesprint", "Toggle sprint", false,
                Opt.toggle("togglesprint.hud", "Show status HUD", true)));
        add(new Mod("sky", "Sky colour changer", false,
                Opt.color("sky.color", "Sky colour", 0x78A7FF), Opt.color("sky.cloud", "Cloud colour", 0xFFFFFF),
                Opt.color("sky.fog", "Fog colour", 0xC0D8FF), Opt.toggle("sky.rainbow", "Rainbow sky", false)));
        add(new Mod("keys", "Keystrokes HUD", false,
                Opt.slider("keys.size", "Key size", 14, 36, 22, ""), Opt.toggle("keys.mouse", "Show mouse buttons", true),
                Opt.toggle("keys.cps", "Show CPS", true), Opt.toggle("keys.space", "Show space bar", true),
                Opt.toggle("keys.bg", "Background", true), Opt.color("keys.pressed", "Pressed colour", 0xFFFFFF), Opt.color("keys.text", "Text colour", 0xFFFFFF)));
        add(new Mod("skin3d", "3D skin HUD", false,
                Opt.slider("skin3d.w", "Size", 30, 120, 50, ""), Opt.slider("skin3d.turn", "Turn the player", -40, 40, 0, ""),
                Opt.toggle("skin3d.look", "Follows your up/down look", true), Opt.toggle("skin3d.bg", "Background", false)));
        add(new Mod("hitcolor", "Player hit colour", false,
                Opt.color("hitcolor.color", "Hit colour", 0x00FFFF), Opt.toggle("hitcolor.players", "Players only", false),
                Opt.toggle("hitcolor.noRed", "Remove the red hurt flash", true)));
        add(new Mod("hitbox", "Hitbox colour", false,
                Opt.toggle("hitbox.show", "Show hitboxes (like F3+B)", true), Opt.color("hitbox.color", "Hitbox colour", 0x00FFFF), Opt.toggle("hitbox.rainbow", "Rainbow", false)));
        add(new Mod("fullbright", "Fullbright", false));
        add(new Mod("lowshield", "Low shield", false,
                Opt.slider("lowshield.amount", "How low", 5, 60, 25, "")));
        add(new Mod("lowfire", "Low fire", false,
                Opt.slider("lowfire.amount", "How low", 5, 60, 30, "")));
        add(new Mod("itemphys", "Drop item physics", false,
                Opt.toggle("itemphys.noBob", "Stop bobbing and spinning", true)));
        add(new Mod("freelook", "Free look", true,
                Opt.cycle("freelook.mode", "Key mode", 1, "Hold", "Toggle"), Opt.toggle("freelook.invertY", "Invert Y", false)));
        add(new Mod("minidebug", "Minimal debug screen", false,
                Opt.toggle("minidebug.xyz", "Show XYZ", true), Opt.toggle("minidebug.facing", "Show facing", true),
                Opt.toggle("minidebug.biome", "Show biome", true), Opt.toggle("minidebug.fps", "Show FPS", true),
                Opt.toggle("minidebug.light", "Show light level", false)));
    }
}
