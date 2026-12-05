package dev.robin.client.mixin;

import dev.robin.client.Cfg;
import dev.robin.client.Mods;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Player hit colour: tints a hurt entity with your colour and (optionally) removes the red flash. */
@Mixin(LivingEntityRenderer.class)
public class HitColorMixin {
    @Inject(method = "getOverlay", at = @At("RETURN"), cancellable = true, require = 0)
    private static void robinui$overlay(LivingEntityRenderState s, float p, CallbackInfoReturnable<Integer> cir) {
        if (!Mods.on("hitcolor") || !Cfg.b("hitcolor.noRed", true)) return;
        if (Cfg.b("hitcolor.players", false) && !(s instanceof PlayerEntityRenderState)) return;
        if (p <= 0f && cir.getReturnValueI() != OverlayTexture.DEFAULT_UV) cir.setReturnValue(OverlayTexture.DEFAULT_UV);
    }

    @Inject(method = "getMixColor", at = @At("RETURN"), cancellable = true, require = 0)
    private void robinui$mix(LivingEntityRenderState s, CallbackInfoReturnable<Integer> cir) {
        if (!Mods.on("hitcolor")) return;
        if (Cfg.b("hitcolor.players", false) && !(s instanceof PlayerEntityRenderState)) return;
        boolean hurt;
        try { hurt = s.hurt; } catch (Throwable t) { return; }
        if (hurt) cir.setReturnValue(0xFF000000 | Cfg.color("hitcolor.color", 0x00FFFF));
    }
}
