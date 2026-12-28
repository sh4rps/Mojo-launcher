package dev.robin.client.gui;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import dev.robin.client.module.Setting;

import java.util.List;

/** Not a toggleable feature - just the always-active color/opacity/blur/radius settings the whole
 * Click GUI (and HUD editor / crosshair editor chrome) reads every frame. Hidden from the module list;
 * reachable via its own "Theme" button, matching the reference image's Theme Editor window. */
public class ThemeModule extends Module {
    public final Setting<Integer> primaryColor = add(Setting.color("Primary Color", "Main panel/background color", 0xFF15121F));
    public final Setting<Integer> accentColor = add(Setting.color("Accent Color", "Highlight/selected color", 0xFF8B5CF6));
    public final Setting<Integer> backgroundColor = add(Setting.color("Background", "Card background color", 0xFF1E1A2E));
    public final Setting<Float> uiOpacity = add(Setting.floatRange("UI Opacity", "Overall GUI opacity", 0.95f, 0.3f, 1f, 0.05f));
    public final Setting<java.lang.Boolean> blur = add(Setting.bool("Blur Background", "Blur the world behind GUI windows", true));
    public final Setting<Float> blurIntensity = add(Setting.floatRange("Blur Intensity", "How dark/strong the blur backdrop is", 0.55f, 0.1f, 1f, 0.05f));
    public final Setting<Integer> borderRadius = add(Setting.intRange("Border Radius", "Panel corner rounding", 6, 0, 16));
    public final Setting<String> preset = add(Setting.enumOf("Preset Theme", "Quick color presets", "Purple",
            List.of("Dark", "Light", "Purple", "Blue", "Red", "Green")));

    public ThemeModule() {
        super("Theme", "Colors, opacity, blur and corner radius for the whole client UI", Category.SYSTEM);
        setHidden(true);
        setEnabled(true);
        applyPreset("Purple");
    }

    public void applyPreset(String name) {
        switch (name) {
            case "Dark" -> { primaryColor.setValue(0xFF121212); accentColor.setValue(0xFF4A90E2); backgroundColor.setValue(0xFF1A1A1A); }
            case "Light" -> { primaryColor.setValue(0xFFF2F2F5); accentColor.setValue(0xFF4A90E2); backgroundColor.setValue(0xFFFFFFFF); }
            case "Purple" -> { primaryColor.setValue(0xFF15121F); accentColor.setValue(0xFF8B5CF6); backgroundColor.setValue(0xFF1E1A2E); }
            case "Blue" -> { primaryColor.setValue(0xFF0F1A2A); accentColor.setValue(0xFF3A8DFF); backgroundColor.setValue(0xFF152238); }
            case "Red" -> { primaryColor.setValue(0xFF200C0C); accentColor.setValue(0xFFE23D3D); backgroundColor.setValue(0xFF2A1313); }
            case "Green" -> { primaryColor.setValue(0xFF0E1F13); accentColor.setValue(0xFF3DCB6C); backgroundColor.setValue(0xFF13291B); }
            default -> {}
        }
        preset.setValue(name);
    }

    public int primary() { return withOpacity(primaryColor.getValue()); }
    public int background() { return withOpacity(backgroundColor.getValue()); }
    public int accent() { return accentColor.getValue(); }
    public int radius() { return borderRadius.getValue(); }

    private int withOpacity(int argb) {
        int alpha = (int) (((argb >>> 24) / 255f) * uiOpacity.getValue() * 255f);
        return (alpha << 24) | (argb & 0x00FFFFFF);
    }
}
