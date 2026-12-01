package dev.robin.vulkanextra.mixin;

import dev.robin.vulkanextra.Cfg;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.state.LevelRenderState;
import net.minecraft.client.renderer.state.WeatherRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WeatherEffectRenderer.class)
public class WeatherMixin {
    @Inject(method = "render(Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/state/WeatherRenderState;)V",
            at = @At("HEAD"), cancellable = true)
    private void vulkanextra$render3(MultiBufferSource src, Vec3 pos, WeatherRenderState st, CallbackInfo ci) {
        if (!Cfg.on("weather")) ci.cancel();
    }

    @Inject(method = "render(Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/state/WeatherRenderState;Lnet/minecraft/client/renderer/state/LevelRenderState;)V",
            at = @At("HEAD"), cancellable = true)
    private void vulkanextra$render4(MultiBufferSource src, Vec3 pos, WeatherRenderState st, LevelRenderState ls, CallbackInfo ci) {
        if (!Cfg.on("weather")) ci.cancel();
    }
}
