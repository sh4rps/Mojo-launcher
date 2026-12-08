package dev.rix.client.mixin;

import dev.rix.client.Cfg;
import dev.rix.client.Mods;
import net.minecraft.client.render.entity.state.EntityHitbox;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Recolours the white hitbox outline (the red eye-height box and blue look line keep their colours). */
@Mixin(EntityHitbox.class)
public abstract class HitboxColorMixin {
    @Shadow @Final private float red;
    @Shadow @Final private float green;
    @Shadow @Final private float blue;

    private boolean rixclient$white() { return red == 1f && green == 1f && blue == 1f; }

    private static int rixclient$rgb() {
        if (Cfg.b("hitbox.rainbow", false)) return java.awt.Color.HSBtoRGB((System.currentTimeMillis() % 3000) / 3000f, 0.9f, 1f) & 0xFFFFFF;
        return Cfg.color("hitbox.color", 0x00FFFF);
    }

    @Inject(method = "red", at = @At("RETURN"), cancellable = true, require = 0)
    private void rixclient$r(CallbackInfoReturnable<Float> cir) { if (Mods.on("hitbox") && rixclient$white()) cir.setReturnValue(((rixclient$rgb() >> 16) & 255) / 255f); }

    @Inject(method = "green", at = @At("RETURN"), cancellable = true, require = 0)
    private void rixclient$g(CallbackInfoReturnable<Float> cir) { if (Mods.on("hitbox") && rixclient$white()) cir.setReturnValue(((rixclient$rgb() >> 8) & 255) / 255f); }

    @Inject(method = "blue", at = @At("RETURN"), cancellable = true, require = 0)
    private void rixclient$b(CallbackInfoReturnable<Float> cir) { if (Mods.on("hitbox") && rixclient$white()) cir.setReturnValue((rixclient$rgb() & 255) / 255f); }
}
