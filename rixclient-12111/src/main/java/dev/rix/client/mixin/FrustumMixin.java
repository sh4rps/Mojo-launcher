package dev.rix.client.mixin;

import dev.rix.client.CamCull;
import net.minecraft.client.render.Frustum;
import net.minecraft.util.math.Box;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 1st Person Camera Render: chunk sections / particles / anything fully behind the camera are not visible. */
@Mixin(Frustum.class)
public class FrustumMixin {
    @Inject(method = "isVisible(Lnet/minecraft/util/math/Box;)Z", at = @At("HEAD"), cancellable = true, require = 0)
    private void rixclient$camCull(Box box, CallbackInfoReturnable<Boolean> cir) {
        if (CamCull.behind(box)) cir.setReturnValue(false);
    }
}
