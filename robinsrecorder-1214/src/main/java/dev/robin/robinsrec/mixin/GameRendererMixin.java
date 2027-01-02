package dev.robin.robinsrec.mixin;

import dev.robin.robinsrec.RecorderManager;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** After the game has drawn the full frame (world + HUD) into its main framebuffer. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "render(Lnet/minecraft/client/render/RenderTickCounter;Z)V", at = @At("RETURN"))
    private void robinsrec$onFrameEnd(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
        try {
            RecorderManager.onFrameEnd();
        } catch (Throwable ignored) {
            // recording must never crash the game
        }
    }
}
