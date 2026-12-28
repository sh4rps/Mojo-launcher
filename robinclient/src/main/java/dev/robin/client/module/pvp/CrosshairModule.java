package dev.robin.client.module.pvp;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import dev.robin.client.module.Setting;

import java.util.List;

/** Settings-only module; the actual drawing happens in dev.robin.client.gui.CrosshairRenderer. */
public class CrosshairModule extends Module {
    public final Setting<String> shape = add(Setting.enumOf("Shape", "Crosshair shape", "Classic",
            List.of("Classic", "Dot", "Circle", "Square", "Plus")));
    public final Setting<Float> size = add(Setting.floatRange("Size", "Overall size", 10f, 2f, 40f, 1f));
    public final Setting<Float> thickness = add(Setting.floatRange("Thickness", "Line thickness", 1f, 1f, 6f, 0.5f));
    public final Setting<Float> gap = add(Setting.floatRange("Gap", "Gap from center", 2f, 0f, 20f, 1f));
    public final Setting<Boolean> outline = add(Setting.bool("Outline", "Draw a dark outline for contrast", true));
    public final Setting<Integer> color = add(Setting.color("Color", "Crosshair color", 0xFFFFFFFF));
    public final Setting<Boolean> dynamic = add(Setting.bool("Dynamic", "Spread with attack cooldown", true));
    public final Setting<Boolean> hitColorEnabled = add(Setting.bool("Hit Color", "Flash a different color right after you land a hit", true));
    public final Setting<Integer> hitColor = add(Setting.color("Hit Flash Color", "Color used for the post-hit flash", 0xFFFF5555));
    public final Setting<Boolean> hideVanilla = add(Setting.bool("Replace Vanilla Crosshair", "Hide the default crosshair and draw this one instead", true));

    public CrosshairModule() {
        super("Crosshair Customizer", "Custom crosshair shape, size and color", Category.PVP);
        setEnabled(true);
    }
}
