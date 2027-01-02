package dev.robin.robinsrec.mixin;

import net.minecraft.client.gl.Framebuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Gives the recorder the main framebuffer's OpenGL id and size without reflection. */
@Mixin(Framebuffer.class)
public interface FramebufferAccessor {
    @Accessor("fbo")
    int robinsrec$getFbo();

    @Accessor("textureWidth")
    int robinsrec$getTextureWidth();

    @Accessor("textureHeight")
    int robinsrec$getTextureHeight();
}
