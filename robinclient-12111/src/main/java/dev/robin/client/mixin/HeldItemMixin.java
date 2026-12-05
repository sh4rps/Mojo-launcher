package dev.robin.client.mixin;

import dev.robin.client.Cfg;
import dev.robin.client.Mods;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public class HeldItemMixin {
    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"), require = 0)
    private void robinui$lowIn(AbstractClientPlayerEntity p, float tp, float pitch, Hand hand, float swing, ItemStack item, float equip,
                               MatrixStack m, OrderedRenderCommandQueue q, int light, CallbackInfo ci) {
        if (Mods.on("lowshield") && item.isOf(Items.SHIELD)) m.translate(0f, -Cfg.i("lowshield.amount", 25) / 100f, 0f);
    }

    @Inject(method = "renderFirstPersonItem", at = @At("RETURN"), require = 0)
    private void robinui$lowOut(AbstractClientPlayerEntity p, float tp, float pitch, Hand hand, float swing, ItemStack item, float equip,
                                MatrixStack m, OrderedRenderCommandQueue q, int light, CallbackInfo ci) {
        if (Mods.on("lowshield") && item.isOf(Items.SHIELD)) m.translate(0f, Cfg.i("lowshield.amount", 25) / 100f, 0f);
    }
}
