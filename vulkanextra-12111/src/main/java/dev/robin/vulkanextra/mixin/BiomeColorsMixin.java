package dev.robin.vulkanextra.mixin;

import dev.robin.vulkanextra.Cfg;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BiomeColors.class)
public class BiomeColorsMixin {
    @Inject(method = "getAverageGrassColor", at = @At("HEAD"), cancellable = true)
    private static void vulkanextra$grass(BlockAndTintGetter g, BlockPos p, CallbackInfoReturnable<Integer> cir) {
        if (!Cfg.on("grass")) cir.setReturnValue(0x91BD59);
    }

    @Inject(method = "getAverageFoliageColor", at = @At("HEAD"), cancellable = true)
    private static void vulkanextra$foliage(BlockAndTintGetter g, BlockPos p, CallbackInfoReturnable<Integer> cir) {
        if (!Cfg.on("foliage")) cir.setReturnValue(0x77AB2F);
    }

    @Inject(method = "getAverageDryFoliageColor", at = @At("HEAD"), cancellable = true)
    private static void vulkanextra$dry(BlockAndTintGetter g, BlockPos p, CallbackInfoReturnable<Integer> cir) {
        if (!Cfg.on("foliage")) cir.setReturnValue(0x8B6F4E);
    }

    @Inject(method = "getAverageWaterColor", at = @At("HEAD"), cancellable = true)
    private static void vulkanextra$water(BlockAndTintGetter g, BlockPos p, CallbackInfoReturnable<Integer> cir) {
        if (!Cfg.on("water")) cir.setReturnValue(0x3F76E4);
    }
}
