package dev.robin.gpucpubooster;

import net.fabricmc.api.ClientModInitializer;

/** GPU and CPU Booster: all optimizations are always on. */
public class BoosterClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        System.out.println("[gpucpubooster] GPU and CPU Booster active (player culling, entity culling, tree culling, world culling, fast world load)");
    }
}
