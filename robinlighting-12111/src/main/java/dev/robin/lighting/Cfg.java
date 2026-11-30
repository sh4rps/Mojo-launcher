package dev.robin.lighting;

import net.fabricmc.loader.api.FabricLoader;
import java.io.*;
import java.nio.file.Path;
import java.util.Properties;

public final class Cfg {
    public static boolean enabled = true;
    public static int strength = 100; // shadow strength in corners, 0..100
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("robinlighting.properties");
    private Cfg() { }

    public static void load() {
        try (InputStream in = new FileInputStream(FILE.toFile())) {
            Properties p = new Properties(); p.load(in);
            enabled = Boolean.parseBoolean(p.getProperty("enabled", "true"));
            strength = Math.max(0, Math.min(100, Integer.parseInt(p.getProperty("strength", "100"))));
        } catch (Exception ignored) { }
    }
    public static void save() {
        try (OutputStream out = new FileOutputStream(FILE.toFile())) {
            Properties p = new Properties();
            p.setProperty("enabled", "" + enabled); p.setProperty("strength", "" + strength);
            p.store(out, "Robin Lighting");
        } catch (Exception ignored) { }
    }
}
