package dev.rix.client;

import net.fabricmc.loader.api.FabricLoader;

import java.io.*;
import java.nio.file.Path;
import java.util.Properties;

/** One small key/value store for every RixClient module. Saved to config/rixclient.properties. */
public final class Cfg {
    private Cfg() { }
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("rixclient.properties");
    private static final Properties P = new Properties();
    private static boolean dirty;

    public static void load() {
        try (InputStream in = new FileInputStream(FILE.toFile())) { P.load(in); } catch (Exception ignored) { }
    }

    public static void save() {
        try (OutputStream out = new FileOutputStream(FILE.toFile())) { P.store(out, "Rix Client"); dirty = false; } catch (Exception ignored) { }
    }

    public static void saveIfDirty() { if (dirty) save(); }

    public static boolean b(String k, boolean d) { String v = P.getProperty(k); return v == null ? d : Boolean.parseBoolean(v); }
    public static int i(String k, int d) { try { return Integer.parseInt(P.getProperty(k)); } catch (Exception e) { return d; } }
    public static String s(String k, String d) { String v = P.getProperty(k); return v == null ? d : v; }
    public static void set(String k, Object v) { P.setProperty(k, String.valueOf(v)); dirty = true; }
    public static java.util.Set<String> keys() { return P.stringPropertyNames(); }
    public static void remove(String k) { P.remove(k); dirty = true; }
    public static void toggle(String k, boolean d) { set(k, !b(k, d)); save(); }

    // helpers for colours stored as 0xRRGGBB
    public static int color(String k, int d) { return i(k, d) & 0xFFFFFF; }
}
