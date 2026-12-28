package dev.robin.client.module.visual;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;

/** Settings-only for now - overlay-render cancel hook scoped for a follow-up build. */
public class CustomFireOverlayModule extends Module {
    public CustomFireOverlayModule() { super("Custom Fire Overlay", "Hide the full-screen fire overlay (coming in a follow-up update)", Category.VISUAL); }
}
