package dev.robin.gpucpubooster.mixin;

import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Fast world load: gives the "Main" background worker pool (chunk building / world generation)
 * a few more threads than vanilla, so terrain is built faster when you join a world.
 */
@Mixin(Util.class)
public abstract class UtilMixin {
    @Inject(method = "getAvailableBackgroundThreads", at = @At("RETURN"), cancellable = true)
    private static void booster$moreWorkers(CallbackInfoReturnable<Integer> cir) {
        try {
            int cores = Runtime.getRuntime().availableProcessors();
            int want = Math.min(12, cores + 2);
            if (cir.getReturnValue() < want) cir.setReturnValue(want);
        } catch (Throwable ignored) {
        }
    }
}
