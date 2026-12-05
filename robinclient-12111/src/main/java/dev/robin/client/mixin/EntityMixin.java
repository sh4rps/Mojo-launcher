package dev.robin.client.mixin;

import dev.robin.client.Cam;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public class EntityMixin {
    @Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true, require = 0)
    private void robinui$freeLook(double dx, double dy, CallbackInfo ci) {
        if (Cam.freeOn && (Object) this == MinecraftClient.getInstance().player) { Cam.look(dx, dy); ci.cancel(); }
    }
}
