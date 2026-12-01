package dev.robin.vulkanextra.mixin;

import dev.robin.vulkanextra.AnimCategory;
import dev.robin.vulkanextra.Cfg;
import net.minecraft.client.renderer.texture.SpriteContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Stops the frame counter of an animated sprite, so the texture is never re-uploaded. */
@Mixin(SpriteContents.AnimationState.class)
public class SpriteAnimMixin implements AnimCategory {
    @Unique private String vulkanextra$cat = "a_other";

    @Override public void vulkanextra$setCategory(String key) { this.vulkanextra$cat = key; }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void vulkanextra$tick(CallbackInfo ci) {
        if (!Cfg.on("animations") || !Cfg.on(vulkanextra$cat)) ci.cancel();
    }
}
