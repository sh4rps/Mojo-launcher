package dev.robin.vulkansmooth.mixin;

import dev.robin.vulkansmooth.PipelineCacheStore;
import net.vulkanmod.vulkan.shader.Pipeline;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Pipeline.class, remap = false)
public abstract class PipelineCacheMixin {
    @Inject(method = "createPipelineCache", at = @At("HEAD"), cancellable = true, require = 0)
    private static void vs$create(CallbackInfoReturnable<Long> cir) {
        long h = PipelineCacheStore.create();
        if (h != 0) cir.setReturnValue(h);
    }

    @Inject(method = "destroyPipelineCache", at = @At("HEAD"), require = 0)
    private static void vs$save(CallbackInfo ci) { PipelineCacheStore.save(); }
}
