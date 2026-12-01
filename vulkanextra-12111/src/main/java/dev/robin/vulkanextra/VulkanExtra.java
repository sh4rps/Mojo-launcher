package dev.robin.vulkanextra;

import net.fabricmc.api.ClientModInitializer;

public class VulkanExtra implements ClientModInitializer {
    @Override public void onInitializeClient() { Cfg.load(); }
}
