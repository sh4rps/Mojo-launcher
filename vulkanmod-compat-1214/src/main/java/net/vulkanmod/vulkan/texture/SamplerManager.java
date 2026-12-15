package net.vulkanmod.vulkan.texture;

import it.unimi.dsi.fastutil.shorts.Short2LongMap;
import it.unimi.dsi.fastutil.shorts.Short2LongOpenHashMap;
import net.vulkanmod.vulkan.device.DeviceManager;
import org.apache.commons.lang3.Validate;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkSamplerCreateInfo;
import org.lwjgl.vulkan.VkSamplerReductionModeCreateInfo;

import java.nio.LongBuffer;

import static net.vulkanmod.vulkan.Vulkan.getVkDevice;
import static org.lwjgl.system.MemoryStack.stackPush;
import static org.lwjgl.vulkan.VK10.*;
import static org.lwjgl.vulkan.VK12.VK_SAMPLER_REDUCTION_MODE_MAX;
import static org.lwjgl.vulkan.VK12.VK_SAMPLER_REDUCTION_MODE_MIN;

public abstract class SamplerManager {
    public static final int ADDRESS_MODE_BITS = 2;
    public static final int REDUCTION_MODE_BITS = 2;
    public static final int COMPARE_OP_BITS = 3;

    public static final int ADDRESS_MODE_MASK = 3;
    public static final int REDUCTION_MODE_MASK = 3;
    public static final int COMPARE_OP_MASK = 7;

    public static final int ADDRESS_MODE_U_OFFSET = 0;
    public static final int ADDRESS_MODE_V_OFFSET = 2;
    public static final int MIN_FILTER_OFFSET = 4;
    public static final int MAG_FILTER_OFFSET = 5;
    public static final int MIPMAP_MODE_OFFSET = 6;
    public static final int ANISOTROPY_OFFSET = 7;
    public static final int COMPARE_ENABLED_OFFSET = 8;
    public static final int COMPARE_OP_OFFSET = 9;
    public static final int REDUCTION_MODE_ENABLE_OFFSET = 12;
    public static final int REDUCTION_MODE_OFFSET = 13;

    public static final int ADDRESS_MODE_MASK = 3;
    public static final int REDUCTION_MODE_MASK = 3;
    public static final int COMPARE_OP_MASK = 7;
public abstract class SamplerManager {
    static final float MIP_BIAS = -0.5f;

    static final Short2LongMap SAMPLERS = new Short2LongOpenHashMap();

    public static long getSampler(int addressModeU, int addressModeV,
                                  int minFilter, int magFilter, int mipmapMode, float maxLod,
                                  boolean anisotropy, float maxAnisotropy, int reductionMode)
    {
        SamplerInfo samplerInfo = new SamplerInfo(addressModeU, addressModeV,
                                                  minFilter, magFilter, mipmapMode, maxLod,
                                                  anisotropy, maxAnisotropy, reductionMode);

        return getSampler(samplerInfo);
    }

    public static long getSampler(SamplerInfo samplerInfo) {
        long sampler = SAMPLERS.getOrDefault(samplerInfo, 0L);

        if (sampler == 0L) {
            sampler = createTextureSampler(maxLod, flags);
            SAMPLERS.put(key, sampler);
        }

        return sampler;
    }

    public static long getDefaultSampler() {
        return getSampler(false, false, 0);
    }

    public static long createTextureSampler(SamplerInfo sampler) {
        int state = sampler.encodedState;

        try (MemoryStack stack = stackPush()) {

            VkSamplerCreateInfo samplerInfo = VkSamplerCreateInfo.calloc(stack);
            samplerInfo.sType(VK_STRUCTURE_TYPE_SAMPLER_CREATE_INFO);

            if ((flags & LINEAR_FILTERING_BIT) != 0) {
                samplerInfo.magFilter(VK_FILTER_LINEAR);
                samplerInfo.minFilter(VK_FILTER_LINEAR);
            } else {
                samplerInfo.magFilter(VK_FILTER_NEAREST);
                samplerInfo.minFilter(VK_FILTER_NEAREST);
            }

            if ((flags & CLAMP_BIT) != 0) {
                samplerInfo.addressModeU(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE);
                samplerInfo.addressModeV(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE);
                samplerInfo.addressModeW(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE);
            } else {
                samplerInfo.addressModeU(VK_SAMPLER_ADDRESS_MODE_REPEAT);
                samplerInfo.addressModeV(VK_SAMPLER_ADDRESS_MODE_REPEAT);
                samplerInfo.addressModeW(VK_SAMPLER_ADDRESS_MODE_REPEAT);
            }

            samplerInfo.anisotropyEnable(false);
            //samplerInfo.maxAnisotropy(16.0f);
            samplerInfo.borderColor(VK_BORDER_COLOR_INT_OPAQUE_WHITE);
            samplerInfo.unnormalizedCoordinates(false);
            samplerInfo.compareEnable(sampler.compareEnabled());
            samplerInfo.compareOp(sampler.getCompareOp());

            samplerInfo.mipmapMode(sampler.getMipmapMode());
            samplerInfo.maxLod(sampler.getMaxLod());
            samplerInfo.minLod(0.0F);
            samplerInfo.mipLodBias(0.0F);

            //Reduction Mode
            if ((flags & (REDUCTION_MAX_BIT | REDUCTION_MIN_BIT)) != 0) {
                VkSamplerReductionModeCreateInfo reductionModeInfo = VkSamplerReductionModeCreateInfo.calloc(stack);
                reductionModeInfo.sType$Default();
                reductionModeInfo.reductionMode((flags & REDUCTION_MAX_BIT) != 0 ? VK_SAMPLER_REDUCTION_MODE_MAX : VK_SAMPLER_REDUCTION_MODE_MIN);
                samplerInfo.pNext(reductionModeInfo.address());
            }

            LongBuffer pTextureSampler = stack.mallocLong(1);

            if (vkCreateSampler(getVkDevice(), samplerInfo, null, pTextureSampler) != VK_SUCCESS) {
                throw new RuntimeException("Failed to create texture sampler");
            }

            return pTextureSampler.get(0);
        }
    }

    public static void cleanUp() {
        for (long id : SAMPLERS.values()) {
            vkDestroySampler(DeviceManager.vkDevice, id, null);
        }
    }

    static int getEncodedState(int addressModeU, int addressModeV,
                               int minFilter, int magFilter, int mipmapMode,
                               boolean anisotropy,
                               boolean compare, int compareOp,
                               int reductionMode)
    {
        int encodedState = (addressModeU & ADDRESS_MODE_MASK) << ADDRESS_MODE_U_OFFSET;
        encodedState |= (addressModeV & ADDRESS_MODE_MASK) << ADDRESS_MODE_V_OFFSET;
        encodedState |= (minFilter & 1) << MIN_FILTER_OFFSET;
        encodedState |= (magFilter & 1) << MAG_FILTER_OFFSET;
        encodedState |= (mipmapMode & 1) << MIPMAP_MODE_OFFSET;
        encodedState |= ((anisotropy ? 1 : 0) & 1) << ANISOTROPY_OFFSET;
        encodedState |= ((compare ? 1 : 0) & 1) << COMPARE_ENABLED_OFFSET;
        encodedState |= (compareOp & COMPARE_OP_MASK) << COMPARE_OP_OFFSET;
        encodedState |= (reductionMode != -1 ? 1 : 0) << REDUCTION_MODE_ENABLE_OFFSET;
        encodedState |= (reductionMode & REDUCTION_MODE_MASK) << REDUCTION_MODE_OFFSET;

        return encodedState;
    }

}
