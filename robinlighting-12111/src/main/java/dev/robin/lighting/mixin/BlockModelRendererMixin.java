package dev.robin.lighting.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.robin.lighting.Cfg;
import dev.robin.lighting.FakeSmooth;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.block.BlockModelRenderer;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockRenderView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Coerce;

import java.util.List;

@Mixin(BlockModelRenderer.class)
public class BlockModelRendererMixin {
    @Inject(method = "renderQuadsFlat", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/block/BlockModelRenderer;renderQuad(Lnet/minecraft/world/BlockRenderView;Lnet/minecraft/block/BlockState;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/client/render/VertexConsumer;Lnet/minecraft/client/util/math/MatrixStack$Entry;Lnet/minecraft/client/render/model/BakedQuad;Lnet/minecraft/client/render/block/BlockModelRenderer$LightmapCache;I)V"))
    private void robinlighting$fake(BlockRenderView world, BlockState state, BlockPos pos, int light, int overlay, boolean bl,
                                    MatrixStack ms, VertexConsumer vc, List<BakedQuad> quads, @Coerce Object cache,
                                    CallbackInfo ci, @Local BakedQuad quad) {
        if (!Cfg.enabled) return;
        try {
            LightmapCacheAccessor c = (LightmapCacheAccessor) cache;
            FakeSmooth.apply(world, state, pos, quad, c.robinlighting$fs(), c.robinlighting$is());
        } catch (Throwable t) { Cfg.enabled = false; t.printStackTrace(); }
    }
}
