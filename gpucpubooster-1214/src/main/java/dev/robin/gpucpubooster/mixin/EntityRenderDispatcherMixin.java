package dev.robin.gpucpubooster.mixin;

import dev.robin.gpucpubooster.Occlusion;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Player culling and entity culling+.
 * When an entity is completely hidden behind solid blocks (or hidden behind walls for players),
 * its body, armor, items, fire and shadow are not drawn. Its nametag is still drawn normally.
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
    @Shadow
    private World world;

    @Inject(
            method = "render(Lnet/minecraft/entity/Entity;DDDFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/client/render/entity/EntityRenderer;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void booster$cullHidden(Entity entity, double x, double y, double z, float tickDelta,
                                    MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
                                    EntityRenderer renderer, CallbackInfo ci) {
        boolean hide;
        try {
            hide = Occlusion.entityHidden(entity, this.world);
        } catch (Throwable ignored) {
            return; // if the test fails, draw the entity normally
        }
        if (!hide) return;
        ci.cancel();
        // body skipped, but the nametag stays visible (players keep their nametag through walls)
        try {
            EntityRenderState state = renderer.getAndUpdateRenderState(entity, tickDelta);
            Text name = state.displayName;
            if (name != null) {
                Vec3d offset = renderer.getPositionOffset(state);
                matrices.push();
                matrices.translate(x + offset.getX(), y + offset.getY(), z + offset.getZ());
                ((EntityRendererInvoker) renderer).booster$renderLabel(state, name, matrices, vertexConsumers, light);
                matrices.pop();
            }
        } catch (Throwable ignored) {
        }
    }
}
