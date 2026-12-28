package dev.robin.client.module.performance;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import dev.robin.client.module.Setting;

/** Read by EntityRenderDispatcherMixin to cap how far away entities are rendered. */
public class EntityRenderDistanceModule extends Module {
    public final Setting<Integer> maxDistance = add(Setting.intRange("Max Distance", "Entities farther than this (blocks) are not rendered", 48, 8, 128));

    public EntityRenderDistanceModule() { super("Entity Render Distance", "Cap how far away entities render, for more FPS in crowds", Category.PERFORMANCE); }
}
