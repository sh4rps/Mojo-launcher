package dev.rix.client.mixin;

import dev.rix.client.Hud2;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Feeds the TPS display: the server sends a time packet about once a second. */
@Mixin(ClientPlayNetworkHandler.class)
public abstract class TimePacketMixin {
    @Inject(method = "onWorldTimeUpdate", at = @At("HEAD"), require = 0)
    private void rixclient$time(CallbackInfo ci) { Hud2.timePacket(); }
}
