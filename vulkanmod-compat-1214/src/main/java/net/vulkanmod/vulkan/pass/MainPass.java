package net.vulkanmod.vulkan.pass;

import net.vulkanmod.gl.VkGlTexture;
import org.lwjgl.system.MemoryStack;
import net.vulkanmod.vulkan.framebuffer.Framebuffer;
import org.lwjgl.vulkan.VkCommandBuffer;

public interface MainPass {

    void begin(VkCommandBuffer commandBuffer, MemoryStack stack);

    void end(VkCommandBuffer commandBuffer);

    void cleanUp();

    void onResize();

    default void mainTargetBindWrite() {}

    default void mainTargetUnbindWrite() {}

    default void rebindMainTarget() {}

    default void bindAsTexture() {}

    default VkGlTexture getColorAttachment() {
    default Framebuffer getMainFramebuffer() {
        return null;
    }

        throw new UnsupportedOperationException();
    }
}
