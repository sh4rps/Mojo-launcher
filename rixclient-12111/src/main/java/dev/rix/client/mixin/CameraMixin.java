package dev.rix.client.mixin;

import dev.rix.client.Cam;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Camera.class)
public class CameraMixin {
    @ModifyVariable(method = "setRotation", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private float rixclient$yaw(float yaw) {
        var p = MinecraftClient.getInstance().player;
        return Cam.freeOn && p != null ? yaw + (Cam.flYaw - p.getYaw()) : yaw;
    }

    @ModifyVariable(method = "setRotation", at = @At("HEAD"), argsOnly = true, ordinal = 1, require = 0)
    private float rixclient$pitch(float pitch) {
        var p = MinecraftClient.getInstance().player;
        return Cam.freeOn && p != null ? pitch + (Cam.flPitch - p.getPitch()) : pitch;
    }
}
