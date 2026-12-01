package dev.robin.vulkanextra;

import net.fabricmc.loader.api.FabricLoader;
import java.io.*;
import java.nio.file.Path;
import java.util.*;

public final class Cfg {
    private Cfg() { }
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("vulkanextra.properties");
    public static final Map<String, Boolean> V = new LinkedHashMap<>();

    // key -> default (true = feature stays ON, like vanilla)
    public static final String[] KEYS = {
        "particles", "p_block", "p_explosion", "p_smoke", "p_flame", "p_rain", "p_water", "p_redstone", "p_effect",
        "p_crit", "p_heart", "p_portal", "p_firework", "p_note", "p_drip", "p_other",
        "animations", "a_water", "a_lava", "a_fire", "a_portal", "a_other",
        "sun", "moon", "stars", "sunset", "weather", "grass", "foliage", "water"
    };
    static { for (String k : KEYS) V.put(k, true); }

    public static boolean on(String k) { return V.getOrDefault(k, true); }
    public static void set(String k, boolean v) { V.put(k, v); }

    public static void load() {
        try (InputStream in = new FileInputStream(FILE.toFile())) {
            Properties p = new Properties(); p.load(in);
            for (String k : KEYS) V.put(k, Boolean.parseBoolean(p.getProperty(k, "true")));
        } catch (Exception ignored) { }
    }
    public static void save() {
        try (OutputStream out = new FileOutputStream(FILE.toFile())) {
            Properties p = new Properties();
            for (String k : KEYS) p.setProperty(k, "" + on(k));
            p.store(out, "Vulkan Extra");
        } catch (Exception ignored) { }
    }

    /** Particle id (path of the registry key) -> config key. */
    public static String particleGroup(String id) {
        if (id.equals("block") || id.equals("block_marker") || id.equals("block_crumble") || id.equals("falling_dust") || id.equals("dust_pillar") || id.equals("item")) return "p_block";
        if (id.contains("explosion") || id.equals("poof")) return "p_explosion";
        if (id.contains("smoke") || id.equals("cloud")) return "p_smoke";
        if (id.contains("flame") || id.equals("lava") || id.contains("fire") && !id.contains("firework") || id.equals("trial_spawner_detection") || id.contains("copper_fire")) return "p_flame";
        if (id.equals("rain")) return "p_rain";
        if (id.startsWith("dripping_") || id.startsWith("falling_") || id.startsWith("landing_")) return "p_drip";
        if (id.contains("splash") || id.contains("bubble") || id.equals("fishing") || id.equals("underwater") || id.equals("current_down") || id.equals("nautilus")) return "p_water";
        if (id.equals("dust") || id.equals("dust_color_transition")) return "p_redstone";
        if (id.contains("effect") || id.equals("witch") || id.equals("infested") || id.equals("raid_omen") || id.equals("trial_omen") || id.equals("ominous_spawning")) return "p_effect";
        if (id.equals("crit") || id.equals("enchanted_hit") || id.equals("damage_indicator") || id.equals("sweep_attack") || id.equals("flash") && false) return "p_crit";
        if (id.equals("heart") || id.equals("angry_villager") || id.equals("happy_villager") || id.equals("sonic_boom")) return "p_heart";
        if (id.contains("portal") || id.equals("enchant") || id.equals("end_rod")) return "p_portal";
        if (id.equals("firework") || id.equals("flash")) return "p_firework";
        if (id.equals("note")) return "p_note";
        return "p_other";
    }
}
