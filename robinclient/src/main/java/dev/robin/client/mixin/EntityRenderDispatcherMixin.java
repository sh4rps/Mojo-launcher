package dev.robin.client.mixin;

import dev.robin.client.module.Module;
import dev.robin.client.module.ModuleManager;
import dev.robin.client.module.performance.EntityRenderDistanceModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderDispatcher.class)
public class EntityRenderDispatcherMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void robinclient$capRenderDistance(Entity entity, double x, double y, double z, float yaw, float tickDelta,
                                                MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
        for (Module m : ModuleManager.INSTANCE.getAll()) {
            if (m instanceof EntityRenderDistanceModule erd && erd.isEnabled()) {
                var player = MinecraftClient.getInstance().player;
                if (player == null) continue;
                double maxDist = erd.maxDistance.getValue();
                if (entity != player && player.squaredDistanceTo(entity) > maxDist * maxDist) {
                    ci.cancel();
                }
            }
        }
    }
}
