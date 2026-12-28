package aerix.client.mod.cam;

import aerix.client.mod.CamBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 1st Person Camera Render for every Fabric/Quilt version handled by the launcher's bundled
 * client bridge. Targets the Fabric intermediary name of Frustum.isVisible(Box), which is the
 * same from Minecraft 1.16.5 up to 1.21.11 (net.minecraft.class_4604#method_23093), so one small
 * launcher-side hook works across versions instead of a version-specific mod.
 */
@Mixin(targets = "net.minecraft.class_4604")
public class FrustumCamMixin {
    @Inject(method = "method_23093(Lnet/minecraft/class_238;)Z", at = @At("HEAD"),
            cancellable = true, require = 0)
    private void aerix$cameraRender(@Coerce Object box, CallbackInfoReturnable<Boolean> cir) {
        if (CamBridge.behind(this, box)) {
            cir.setReturnValue(Boolean.FALSE);
        }
    }
}
