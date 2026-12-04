package dev.robin.vulkansmooth.mixin;

import dev.robin.vulkansmooth.FramePacer;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class FrameMixin {
    @Inject(method = "runTick", at = @At("HEAD"), require = 0)
    private void vs$head(boolean b, CallbackInfo ci) { FramePacer.begin(); }

    @Inject(method = "runTick", at = @At("TAIL"), require = 0)
    private void vs$tail(boolean b, CallbackInfo ci) { FramePacer.end(); }
}
