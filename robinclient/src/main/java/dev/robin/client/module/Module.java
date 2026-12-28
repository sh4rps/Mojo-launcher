package dev.robin.client.module;

import java.util.ArrayList;
import java.util.List;

/**
 * Base class for every feature in Robin Client. A module is: a name/description/category, an
 * on/off state, an optional keybind (toggle or hold mode), and a list of {@link Setting}s that
 * the Click GUI / HUD editor / crosshair editor / theme editor all read and write generically.
 */
public abstract class Module {
    private final String name;
    private final String description;
    private final Category category;
    private boolean enabled;
    private int keyCode = -1; // GLFW key code, -1 = unbound
    private boolean holdMode = false;
    private boolean hidden = false; // not shown in the normal module list (e.g. Theme)
    private final List<Setting<?>> settings = new ArrayList<>();

    protected Module(String name, String description, Category category) {
        this.name = name;
        this.description = description;
        this.category = category;
    }

    protected <T> Setting<T> add(Setting<T> setting) {
        settings.add(setting);
        return setting;
    }

    public String getName() { return name; }
    public String getDescription() { return description; }
    public Category getCategory() { return category; }
    public List<Setting<?>> getSettings() { return settings; }
    public boolean isHidden() { return hidden; }
    protected void setHidden(boolean hidden) { this.hidden = hidden; }

    public boolean isEnabled() { return enabled; }

    public void setEnabled(boolean value) {
        if (this.enabled == value) return;
        this.enabled = value;
        if (value) onEnable(); else onDisable();
        dev.robin.client.config.RobinConfig.INSTANCE.autosave();
    }

    public void toggle() { setEnabled(!enabled); }

    public int getKeyCode() { return keyCode; }
    public void setKeyCode(int keyCode) { this.keyCode = keyCode; dev.robin.client.config.RobinConfig.INSTANCE.autosave(); }
    public boolean isHoldMode() { return holdMode; }
    public void setHoldMode(boolean holdMode) { this.holdMode = holdMode; dev.robin.client.config.RobinConfig.INSTANCE.autosave(); }

    /** Called once when toggled on. */
    public void onEnable() {}
    /** Called once when toggled off. */
    public void onDisable() {}
    /** Called every client tick while enabled. */
    public void onTick() {}

    public Setting<?> findSetting(String name) {
        for (Setting<?> s : settings) if (s.getName().equals(name)) return s;
        return null;
    }
}
