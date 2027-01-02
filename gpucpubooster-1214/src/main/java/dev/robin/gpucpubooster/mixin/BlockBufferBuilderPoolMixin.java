package dev.robin.gpucpubooster.mixin;

import net.minecraft.client.render.chunk.BlockBufferBuilderPool;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Fast world load: allows a few more chunk builder buffers, so more chunk sections can be built
 * at the same time when a world loads. Vanilla still caps the count by available heap memory.
 */
@Mixin(BlockBufferBuilderPool.class)
public abstract class BlockBufferBuilderPoolMixin {
    @ModifyVariable(method = "allocate", at = @At("HEAD"), argsOnly = true)
    private static int booster$moreBuilders(int maxBuilders) {
        try {
            int want = Math.min(12, Runtime.getRuntime().availableProcessors() + 4);
            return Math.max(maxBuilders, want);
        } catch (Throwable ignored) {
            return maxBuilders;
        }
    }
}
