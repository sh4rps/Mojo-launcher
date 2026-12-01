package dev.robin.vulkanextra.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.robin.vulkanextra.Cfg;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.world.level.MoonPhase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRenderer.class)
public class SkyRendererMixin {
    @Inject(method = "renderSun", at = @At("HEAD"), cancellable = true)
    private void vulkanextra$sun(float f, PoseStack ps, CallbackInfo ci) { if (!Cfg.on("sun")) ci.cancel(); }

    @Inject(method = "renderMoon", at = @At("HEAD"), cancellable = true)
    private void vulkanextra$moon(MoonPhase phase, float f, PoseStack ps, CallbackInfo ci) { if (!Cfg.on("moon")) ci.cancel(); }

    @Inject(method = "renderStars", at = @At("HEAD"), cancellable = true)
    private void vulkanextra$stars(float f, PoseStack ps, CallbackInfo ci) { if (!Cfg.on("stars")) ci.cancel(); }

    @Inject(method = "renderSunriseAndSunset", at = @At("HEAD"), cancellable = true)
    private void vulkanextra$sunset(PoseStack ps, float f, int c, CallbackInfo ci) { if (!Cfg.on("sunset")) ci.cancel(); }
}
