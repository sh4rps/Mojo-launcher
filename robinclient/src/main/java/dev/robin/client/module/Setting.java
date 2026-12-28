package dev.robin.client.module;

import java.util.List;

/**
 * A single configurable value belonging to a {@link Module}. One generic class backs every editor
 * in the client (module settings list, HUD editor side panel, crosshair editor, theme editor) so
 * there is only one save/load path (see RobinConfig) for all of it.
 */
public class Setting<T> {
    private final String name;
    private final String description;
    private final SettingType type;
    private T value;
    private final T defaultValue;

    // numeric bounds (FLOAT / INT)
    private double min;
    private double max;
    private double step = 1.0;

    // ENUM options (display order)
    private List<String> options;

    public Setting(String name, String description, SettingType type, T defaultValue) {
        this.name = name;
        this.description = description;
        this.type = type;
        this.defaultValue = defaultValue;
        this.value = defaultValue;
    }

    public static Setting<Boolean> bool(String name, String description, boolean def) {
        return new Setting<>(name, description, SettingType.BOOLEAN, def);
    }

    public static Setting<Float> floatRange(String name, String description, float def, float min, float max, float step) {
        Setting<Float> s = new Setting<>(name, description, SettingType.FLOAT, def);
        s.min = min; s.max = max; s.step = step;
        return s;
    }

    public static Setting<Integer> intRange(String name, String description, int def, int min, int max) {
        Setting<Integer> s = new Setting<>(name, description, SettingType.INT, def);
        s.min = min; s.max = max; s.step = 1;
        return s;
    }

    public static Setting<Integer> color(String name, String description, int argb) {
        return new Setting<>(name, description, SettingType.COLOR, argb);
    }

    public static Setting<String> string(String name, String description, String def) {
        return new Setting<>(name, description, SettingType.STRING, def);
    }

    public static Setting<String> enumOf(String name, String description, String def, List<String> options) {
        Setting<String> s = new Setting<>(name, description, SettingType.ENUM, def);
        s.options = options;
        return s;
    }

    public String getName() { return name; }
    public String getDescription() { return description; }
    public SettingType getType() { return type; }
    public T getValue() { return value; }
    public void setValue(T value) { this.value = value; }
    public T getDefaultValue() { return defaultValue; }
    public double getMin() { return min; }
    public double getMax() { return max; }
    public double getStep() { return step; }
    public List<String> getOptions() { return options; }

    public boolean asBoolean() { return (Boolean) value; }
    public float asFloat() { return ((Number) value).floatValue(); }
    public int asInt() { return ((Number) value).intValue(); }
    public String asString() { return String.valueOf(value); }
}
