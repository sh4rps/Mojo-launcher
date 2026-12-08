package dev.rix.client.mixin;

import dev.rix.client.Hud;
import net.minecraft.client.gui.DrawContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hides the scoreboard background: fills are skipped only while the scoreboard element is drawing. */
@Mixin(DrawContext.class)
public class DrawFillMixin {
    @Inject(method = "fill(IIIII)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void rixclient$fill(int a, int b, int c, int d, int e, CallbackInfo ci) { if (Hud.noBg) ci.cancel(); }

    @Inject(method = "fill(Lcom/mojang/blaze3d/pipeline/RenderPipeline;IIIII)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void rixclient$fillP(com.mojang.blaze3d.pipeline.RenderPipeline p, int a, int b, int c, int d, int e, CallbackInfo ci) { if (Hud.noBg) ci.cancel(); }
}
