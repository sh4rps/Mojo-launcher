package dev.robin.client.mixin;

import dev.robin.client.Cam;
import dev.robin.client.Cfg;
import dev.robin.client.Mods;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mouse.class)
public class MouseMixin {
    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true, require = 0)
    private void robinui$scroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (Cam.zoomOn && Mods.on("zoom") && Cfg.b("zoom.scroll", true) && vertical != 0) {
            Cfg.set("zoom.factor", Math.max(2, Math.min(12, Cfg.i("zoom.factor", 4) + (vertical > 0 ? 1 : -1))));
            ci.cancel();
        }
    }
}
