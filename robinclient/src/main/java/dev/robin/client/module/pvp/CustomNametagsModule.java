package dev.robin.client.module.pvp;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import dev.robin.client.module.Setting;

/**
 * Settings are live and saved; the actual nametag-renderer hook (a render-distance/visibility
 * mixin into the entity renderer) is scoped for a follow-up build so this first release keeps a
 * small, reliable set of mixins. Toggling this module is currently a no-op in-world.
 */
public class CustomNametagsModule extends Module {
    public final Setting<Integer> color = add(Setting.color("Nametag Color", "Nametag text color", 0xFFFFFFFF));
    public final Setting<Boolean> alwaysShow = add(Setting.bool("Always Show", "Show nametags beyond the usual vanilla range/visibility rules", false));

    public CustomNametagsModule() { super("Custom Nametags", "Recolor / always-show nametags (coming in a follow-up update)", Category.PVP); }
}
