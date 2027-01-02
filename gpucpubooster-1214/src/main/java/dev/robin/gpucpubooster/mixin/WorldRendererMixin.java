package dev.robin.gpucpubooster.mixin;

import dev.robin.gpucpubooster.Occlusion;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.chunk.ChunkBuilder;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * World culling: while chunks are being drawn, a 16x16x16 chunk section that is completely
 * hidden behind solid blocks (behind a mountain, wall or underground) is skipped for every
 * render layer. The section stays built and in memory, only its draw call is skipped.
 */
@Mixin(WorldRenderer.class)
public abstract class WorldRendererMixin {
    @Unique
    private ChunkBuilder.BuiltChunk booster$currentChunk;

    @Redirect(
            method = "renderLayer",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/chunk/ChunkBuilder$BuiltChunk;getData()Lnet/minecraft/client/render/chunk/ChunkBuilder$ChunkData;")
    )
    private ChunkBuilder.ChunkData booster$captureChunk(ChunkBuilder.BuiltChunk chunk) {
        this.booster$currentChunk = chunk;
        return chunk.getData();
    }

    @Redirect(
            method = "renderLayer",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/chunk/ChunkBuilder$ChunkData;isEmpty(Lnet/minecraft/client/render/RenderLayer;)Z")
    )
    private boolean booster$cullHiddenSection(ChunkBuilder.ChunkData data, RenderLayer layer) {
        ChunkBuilder.BuiltChunk chunk = this.booster$currentChunk;
        if (chunk != null) {
            try {
                BlockPos origin = chunk.getOrigin();
                long key = ChunkSectionPos.asLong(origin.getX() >> 4, origin.getY() >> 4, origin.getZ() >> 4);
                if (Occlusion.sectionHidden(key, origin)) return true;
            } catch (Throwable ignored) {
                // draw normally if the test fails
            }
        }
        return data.isEmpty(layer);
    }
}
