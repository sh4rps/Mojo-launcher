package dev.robin.client.mixin;

import dev.robin.client.Cfg;
import dev.robin.client.Mods;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameOverlayRenderer.class)
public class FireMixin {
    @Inject(method = "renderFireOverlay", at = @At("HEAD"), require = 0)
    private static void robinui$lowIn(MatrixStack m, VertexConsumerProvider p, Sprite s, CallbackInfo ci) {
        if (Mods.on("lowfire")) m.translate(0f, -Cfg.i("lowfire.amount", 30) / 100f, 0f);
    }

    @Inject(method = "renderFireOverlay", at = @At("RETURN"), require = 0)
    private static void robinui$lowOut(MatrixStack m, VertexConsumerProvider p, Sprite s, CallbackInfo ci) {
        if (Mods.on("lowfire")) m.translate(0f, Cfg.i("lowfire.amount", 30) / 100f, 0f);
    }
}
