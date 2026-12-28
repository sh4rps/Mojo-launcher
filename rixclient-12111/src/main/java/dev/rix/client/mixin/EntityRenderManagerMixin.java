package dev.rix.client.mixin;

import dev.rix.client.CamCull;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 1st Person Camera Render: entities fully behind the first-person / front camera are skipped. */
@Mixin(EntityRenderManager.class)
public abstract class EntityRenderManagerMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true, require = 0)
    private void rixclient$camCull(Entity entity, Frustum frustum, double x, double y, double z, CallbackInfoReturnable<Boolean> cir) {
        if (entity == null || !CamCull.active()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (entity == mc.player || entity == mc.getCameraEntity() || entity.hasPassengers()) return;
        if (CamCull.behind(entity.getBoundingBox())) cir.setReturnValue(false);
    }
}
