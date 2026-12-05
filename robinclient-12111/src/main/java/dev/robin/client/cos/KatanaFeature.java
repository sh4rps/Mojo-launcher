package dev.robin.client.cos;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;

public class KatanaFeature extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
    public KatanaFeature(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> ctx) { super(ctx); }

    @Override
    public void render(MatrixStack ms, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float yaw, float pitch) {
        try {
            var mc = MinecraftClient.getInstance();
            if (!Cfg.katana || mc.world == null || state.invisible || !Cfg.isSelf(mc.world.getEntityById(state.id))) return;
            KatanaFx.draw(ms, queue, getContextModel().body, light);
        } catch (Throwable ignored) { }
    }
}
