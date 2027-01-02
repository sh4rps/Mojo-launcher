package dev.robin.loddetail;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

public final class Cfg {
    public static int detailDistance = 2;
    public static int radius = 24;
    public static int haze = 45;
    public static boolean enabled = true;

    public static void load() {
        Path f = FabricLoader.getInstance().getConfigDir().resolve("loddetail.properties");
        Properties p = new Properties();
        if (Files.exists(f)) {
            try (InputStream in = Files.newInputStream(f)) { p.load(in); } catch (IOException ignored) { }
        }
        detailDistance = num(p, "detailDistance", detailDistance, 1, 16);
        radius = num(p, "radius", radius, 4, 96);
        haze = num(p, "haze", haze, 0, 100);
        enabled = Boolean.parseBoolean(p.getProperty("enabled", "true"));
        p.setProperty("detailDistance", String.valueOf(detailDistance));
        p.setProperty("radius", String.valueOf(radius));
        p.setProperty("haze", String.valueOf(haze));
        p.setProperty("enabled", String.valueOf(enabled));
        try (OutputStream out = Files.newOutputStream(f)) {
            p.store(out, "LOD Detail. detailDistance = chunks of full detail, beyond it chunks are rendered low-pixel.");
        } catch (IOException ignored) { }
    }

    private static int num(Properties p, String k, int d, int lo, int hi) {
        try { return Math.max(lo, Math.min(hi, Integer.parseInt(p.getProperty(k, String.valueOf(d)).trim()))); }
        catch (Exception e) { return d; }
    }
}