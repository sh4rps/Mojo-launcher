package dev.robin.robinsrec;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.client.MinecraftClient;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Saved recorder settings: FPS, resolution, bitrate. Stored in config/robins-recorder.json. */
public final class RecorderConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static RecorderConfig instance;

    public static final int[] FPS_VALUES = {60, 120};
    public static final int[] RES_VALUES = {720, 1080};
    public static final int[] BITRATE_VALUES = {8, 12, 16, 20, 24};

    public int fps = 60;
    public int shortSide = 720;
    public int bitrateMbps = 12;

    private RecorderConfig() {
    }

    public static synchronized RecorderConfig get() {
        if (instance == null) instance = load();
        return instance;
    }

    private static Path configPath() {
        return MinecraftClient.getInstance().runDirectory.toPath().resolve("config").resolve("robins-recorder.json");
    }

    public static Path outputDir() {
        return MinecraftClient.getInstance().runDirectory.toPath().resolve("robins-recorder");
    }

    private static RecorderConfig load() {
        try {
            Path p = configPath();
            if (Files.isRegularFile(p)) {
                RecorderConfig c = GSON.fromJson(Files.readString(p, StandardCharsets.UTF_8), RecorderConfig.class);
                if (c != null) {
                    c.sanitize();
                    return c;
                }
            }
        } catch (Throwable ignored) {
        }
        return new RecorderConfig();
    }

    private void sanitize() {
        if (!contains(FPS_VALUES, fps)) fps = 60;
        if (!contains(RES_VALUES, shortSide)) shortSide = 720;
        if (!contains(BITRATE_VALUES, bitrateMbps)) bitrateMbps = 12;
    }

    private static boolean contains(int[] values, int v) {
        for (int x : values) if (x == v) return true;
        return false;
    }

    public synchronized void save() {
        try {
            Path p = configPath();
            Files.createDirectories(p.getParent());
            Files.writeString(p, GSON.toJson(this), StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
        }
    }

    public synchronized void nextFps() {
        fps = fps == 60 ? 120 : 60;
        save();
    }

    public synchronized void nextResolution() {
        shortSide = shortSide == 720 ? 1080 : 720;
        save();
    }

    public synchronized void nextBitrate() {
        int i = 0;
        for (; i < BITRATE_VALUES.length; i++) {
            if (BITRATE_VALUES[i] == bitrateMbps) break;
        }
        bitrateMbps = BITRATE_VALUES[(i + 1) % BITRATE_VALUES.length];
        save();
    }
}
