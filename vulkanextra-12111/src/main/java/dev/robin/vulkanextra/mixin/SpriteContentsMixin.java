package dev.robin.vulkanextra.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import dev.robin.vulkanextra.AnimCategory;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SpriteContents.class)
public abstract class SpriteContentsMixin {
    @Shadow public abstract Identifier name();

    @Inject(method = "createAnimationState", at = @At("RETURN"))
    private void vulkanextra$tag(GpuBufferSlice slice, int i, CallbackInfoReturnable<SpriteContents.AnimationState> cir) {
        Object st = cir.getReturnValue();
        if (st instanceof AnimCategory c) c.vulkanextra$setCategory(AnimCategory.of(name().getPath()));
    }
}
