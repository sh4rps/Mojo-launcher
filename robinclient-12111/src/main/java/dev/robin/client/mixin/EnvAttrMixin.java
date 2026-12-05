package dev.robin.client.mixin;

import dev.robin.client.Cam;
import dev.robin.client.Mods;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeInterpolator;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EnvironmentAttributeInterpolator.class)
public class EnvAttrMixin {
    @SuppressWarnings("unchecked")
    @Inject(method = "get", at = @At("RETURN"), cancellable = true, require = 0)
    private <V> void robinui$sky(EnvironmentAttribute<V> attr, float tickProgress, CallbackInfoReturnable<V> cir) {
        if (!Mods.on("sky")) return;
        if (attr == EnvironmentAttributes.SKY_COLOR_VISUAL) cir.setReturnValue((V) Integer.valueOf(Cam.skyRgb("sky.color", 0x78A7FF)));
        else if (attr == EnvironmentAttributes.CLOUD_COLOR_VISUAL) cir.setReturnValue((V) Integer.valueOf(Cam.skyRgb("sky.cloud", 0xFFFFFF)));
        else if (attr == EnvironmentAttributes.FOG_COLOR_VISUAL) cir.setReturnValue((V) Integer.valueOf(Cam.skyRgb("sky.fog", 0xC0D8FF)));
    }
}
