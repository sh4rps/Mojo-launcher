package dev.rix.client.mixin;

import dev.rix.client.CamCull;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.render.block.entity.BlockEntityRenderManager;
import net.minecraft.client.render.block.entity.state.BlockEntityRenderState;
import net.minecraft.util.math.Box;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 1st Person Camera Render: block entities fully behind the camera get no render state this frame. */
@Mixin(BlockEntityRenderManager.class)
public abstract class BlockEntityRenderManagerMixin {
    @Inject(method = "getRenderState", at = @At("HEAD"), cancellable = true, require = 0)
    private void rixclient$camCull(BlockEntity be, float tickProgress, @Coerce Object crumbling, CallbackInfoReturnable<BlockEntityRenderState> cir) {
        if (be == null || !CamCull.active()) return;
        if (CamCull.behind(new Box(be.getPos()))) cir.setReturnValue(null);
    }
}
