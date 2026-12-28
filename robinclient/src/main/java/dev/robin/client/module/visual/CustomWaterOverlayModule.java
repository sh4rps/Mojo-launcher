package dev.robin.client.module.visual;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;

/** Settings-only for now - overlay-render cancel hook scoped for a follow-up build. */
public class CustomWaterOverlayModule extends Module {
    public CustomWaterOverlayModule() { super("Custom Water Overlay", "Hide the underwater overlay (coming in a follow-up update)", Category.VISUAL); }
}
