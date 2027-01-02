package dev.robin.gpucpubooster.mixin;

import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Lets the culling mixin draw the vanilla nametag of an entity whose body was skipped. */
@Mixin(EntityRenderer.class)
public interface EntityRendererInvoker {
    @Invoker("renderLabelIfPresent")
    void booster$renderLabel(EntityRenderState state, Text text, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light);
}
