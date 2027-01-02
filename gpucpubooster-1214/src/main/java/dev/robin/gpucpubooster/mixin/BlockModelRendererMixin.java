package dev.robin.gpucpubooster.mixin;

import net.minecraft.block.BlockState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.block.BlockModelRenderer;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockRenderView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tree culling: leaf faces that touch another leaf block are inside the tree and cannot be seen,
 * so they are skipped while the chunk mesh is built. This gives more FPS in forests and makes
 * chunk building (world loading) faster because fewer quads are built and uploaded.
 */
@Mixin(BlockModelRenderer.class)
public abstract class BlockModelRendererMixin {
    @Inject(method = "renderQuad", at = @At("HEAD"), cancellable = true)
    private void booster$cullLeafFaces(BlockRenderView world, BlockState state, BlockPos pos,
                                       VertexConsumer vertexConsumer, MatrixStack.Entry matrixEntry,
                                       BakedQuad quad, float brightness0, float brightness1,
                                       float brightness2, float brightness3, int light0, int light1,
                                       int light2, int light3, int overlay, CallbackInfo ci) {
        try {
            if (!state.isIn(BlockTags.LEAVES)) return;
            Direction face = quad.getFace();
            if (face == null) return;
            BlockState neighbor = world.getBlockState(pos.offset(face));
            if (neighbor.isIn(BlockTags.LEAVES)) {
                ci.cancel();
            }
        } catch (Throwable ignored) {
            // keep the face if the test fails
        }
    }
}
