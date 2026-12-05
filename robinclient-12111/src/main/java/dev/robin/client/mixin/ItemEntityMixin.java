package dev.robin.client.mixin;

import dev.robin.client.Cfg;
import dev.robin.client.Mods;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.ItemEntityRenderer;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntityRenderer.class)
public class ItemEntityMixin {
    /** Dropped items lie flat on the ground: no bobbing, no spinning. */
    @Inject(method = "render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
            at = @At("HEAD"), require = 0)
    private void robinui$flat(ItemEntityRenderState state, MatrixStack m, OrderedRenderCommandQueue q, CameraRenderState cam, CallbackInfo ci) {
        if (!Mods.on("itemphys")) return;
        if (Cfg.b("itemphys.noBob", true)) { state.age = 0f; state.uniqueOffset = 0f; }
        m.translate(0f, 0.04f, 0f);
        m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90f));
        m.translate(0f, -0.35f, 0f);
    }
}
