package dev.robin.client.module.visual;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import dev.robin.client.module.Setting;

/**
 * Named "ESP" in some clients - deliberately NOT implemented as an x-ray/wallhack here (that would
 * break the "no unfair PvP advantage" rule this client was asked to follow). Settings are live and
 * saved; the actual outline-render hook is scoped for a follow-up build, same as CustomNametags.
 */
public class EntityHighlightModule extends Module {
    public final Setting<Integer> highlightColor = add(Setting.color("Highlight Color", "Outline color for nearby visible players/mobs", 0xFF55FF55));
    public final Setting<java.lang.Boolean> playersOnly = add(Setting.bool("Players Only", "Only highlight players, not mobs", true));

    public EntityHighlightModule() { super("Entity Highlight", "Outline nearby visible entities (not an x-ray - respects walls)", Category.VISUAL); }
}
