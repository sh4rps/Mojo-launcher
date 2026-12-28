package dev.robin.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import dev.robin.client.module.Module;
import dev.robin.client.module.ModuleManager;
import dev.robin.client.module.Setting;
import dev.robin.client.module.SettingType;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * Save/load for the whole client. One JSON "profile" file holds every module's enabled state,
 * keybind and settings (which also covers HUD element position/style, the crosshair and the
 * theme - they are modules too, see ModuleManager). Supports unlimited named profiles plus a
 * per-server auto-switch, matching the "different configurations for different servers" ask.
 */
public class RobinConfig {
    public static final RobinConfig INSTANCE = new RobinConfig();

    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private final Path configDir = FabricLoader.getInstance().getConfigDir().resolve("robinclient");
    private final Path profilesDir = configDir.resolve("profiles");
    private final Path stateFile = configDir.resolve("state.json");

    private String activeProfile = "default";
    private final Map<String, String> serverProfiles = new LinkedHashMap<>();
    private boolean loading = false;

    private RobinConfig() {
        try {
            Files.createDirectories(profilesDir);
        } catch (IOException ignored) {}
    }

    public String getActiveProfile() { return activeProfile; }
    public Map<String, String> getServerProfiles() { return serverProfiles; }

    public List<String> listProfiles() {
        List<String> out = new ArrayList<>();
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(profilesDir, "*.json")) {
            for (Path p : ds) {
                String n = p.getFileName().toString();
                out.add(n.substring(0, n.length() - 5));
            }
        } catch (IOException ignored) {}
        if (out.isEmpty()) out.add("default");
        Collections.sort(out);
        return out;
    }

    /** Call once at startup: loads client-level state, then the active (or per-server-remembered) profile. */
    public void init() {
        loadState();
        load(activeProfile);
    }

    /** Called automatically whenever any setting/toggle/keybind changes - keeps everything persisted. */
    public void autosave() {
        if (loading) return;
        // ModuleManager.INSTANCE is still null while ModuleManager's own constructor is
        // registering modules (a module's constructor can call setEnabled(...) -> here).
        // Skip autosave during that window; the real load() after registration (or the next
        // real change) will persist things properly.
        if (ModuleManager.INSTANCE == null) return;
        save(activeProfile);
    }

    public void save(String profile) {
        if (ModuleManager.INSTANCE == null) return;
        Map<String, Object> root = new LinkedHashMap<>();
        Map<String, Object> modulesOut = new LinkedHashMap<>();
        for (Module m : ModuleManager.INSTANCE.getAll()) {
            Map<String, Object> mOut = new LinkedHashMap<>();
            mOut.put("enabled", m.isEnabled());
            mOut.put("keyCode", m.getKeyCode());
            mOut.put("holdMode", m.isHoldMode());
            Map<String, Object> settingsOut = new LinkedHashMap<>();
            for (Setting<?> s : m.getSettings()) settingsOut.put(s.getName(), s.getValue());
            mOut.put("settings", settingsOut);
            modulesOut.put(m.getName(), mOut);
        }
        root.put("modules", modulesOut);
        try {
            Files.createDirectories(profilesDir);
            try (Writer w = Files.newBufferedWriter(profilesDir.resolve(profile + ".json"), StandardCharsets.UTF_8)) {
                gson.toJson(root, w);
            }
        } catch (IOException ignored) {}
        saveState();
    }

    @SuppressWarnings("unchecked")
    public void load(String profile) {
        Path file = profilesDir.resolve(profile + ".json");
        if (!Files.exists(file)) { activeProfile = profile; saveState(); return; }
        loading = true;
        try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            Type t = new TypeToken<Map<String, Object>>() {}.getType();
            Map<String, Object> root = gson.fromJson(r, t);
            if (root == null) return;
            Object modulesObj = root.get("modules");
            if (!(modulesObj instanceof Map)) return;
            Map<String, Object> modulesIn = (Map<String, Object>) modulesObj;
            for (Module m : ModuleManager.INSTANCE.getAll()) {
                Object mo = modulesIn.get(m.getName());
                if (!(mo instanceof Map)) continue;
                Map<String, Object> mIn = (Map<String, Object>) mo;
                if (mIn.get("keyCode") instanceof Number n) m.setKeyCode(n.intValue());
                if (mIn.get("holdMode") instanceof Boolean b) m.setHoldMode(b);
                Object settingsObj = mIn.get("settings");
                if (settingsObj instanceof Map) {
                    Map<String, Object> settingsIn = (Map<String, Object>) settingsObj;
                    for (Setting<?> s : m.getSettings()) {
                        if (!settingsIn.containsKey(s.getName())) continue;
                        applyRaw(s, settingsIn.get(s.getName()));
                    }
                }
                if (mIn.get("enabled") instanceof Boolean b && b) m.setEnabled(true);
            }
        } catch (Exception ignored) {
        } finally {
            loading = false;
        }
        activeProfile = profile;
        saveState();
    }

    @SuppressWarnings("unchecked")
    private void applyRaw(Setting<?> s, Object raw) {
        if (raw == null) return;
        try {
            switch (s.getType()) {
                case BOOLEAN -> ((Setting<Boolean>) s).setValue((Boolean) raw);
                case FLOAT -> ((Setting<Float>) s).setValue(((Number) raw).floatValue());
                case INT, COLOR -> ((Setting<Integer>) s).setValue(((Number) raw).intValue());
                case STRING, ENUM -> ((Setting<String>) s).setValue(String.valueOf(raw));
            }
        } catch (ClassCastException ignored) {}
    }

    public void createProfile(String name) { save(name); }

    public void deleteProfile(String name) {
        try { Files.deleteIfExists(profilesDir.resolve(name + ".json")); } catch (IOException ignored) {}
    }

    public Path exportProfile(String name) {
        Path src = profilesDir.resolve(name + ".json");
        Path dest = configDir.resolve(name + "-export.json");
        try { Files.copy(src, dest, StandardCopyOption.REPLACE_EXISTING); } catch (IOException ignored) {}
        return dest;
    }

    public void importProfile(Path file, String asName) {
        try { Files.copy(file, profilesDir.resolve(asName + ".json"), StandardCopyOption.REPLACE_EXISTING); } catch (IOException ignored) {}
    }

    public void rememberServer(String address, String profile) {
        serverProfiles.put(address, profile);
        saveState();
    }

    private void loadState() {
        if (!Files.exists(stateFile)) return;
        try (Reader r = Files.newBufferedReader(stateFile, StandardCharsets.UTF_8)) {
            Type t = new TypeToken<Map<String, Object>>() {}.getType();
            Map<String, Object> root = gson.fromJson(r, t);
            if (root == null) return;
            Object ap = root.get("activeProfile");
            if (ap != null) activeProfile = ap.toString();
            Object sp = root.get("serverProfiles");
            if (sp instanceof Map<?, ?> m) {
                for (Map.Entry<?, ?> e : m.entrySet()) serverProfiles.put(String.valueOf(e.getKey()), String.valueOf(e.getValue()));
            }
        } catch (Exception ignored) {}
    }

    private void saveState() {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("activeProfile", activeProfile);
        root.put("serverProfiles", serverProfiles);
        try {
            Files.createDirectories(configDir);
            try (Writer w = Files.newBufferedWriter(stateFile, StandardCharsets.UTF_8)) {
                gson.toJson(root, w);
            }
        } catch (IOException ignored) {}
    }
}
