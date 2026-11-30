package dev.robin.lighting.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.client.render.block.BlockModelRenderer$LightmapCache")
public interface LightmapCacheAccessor {
    @Accessor("fs") float[] robinlighting$fs();
    @Accessor("is") int[] robinlighting$is();
}
