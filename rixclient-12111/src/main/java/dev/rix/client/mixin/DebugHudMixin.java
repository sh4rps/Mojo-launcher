package dev.rix.client.mixin;

import dev.rix.client.Hud;
import dev.rix.client.Mods;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.DebugHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DebugHud.class)
public class DebugHudMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0)
    private void rixclient$mini(DrawContext ctx, CallbackInfo ci) {
        if (Mods.on("minidebug")) { Hud.debugAt = System.currentTimeMillis(); ci.cancel(); }
    }
}
