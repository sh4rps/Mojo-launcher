package dev.robin.loddetail;

import dev.robin.loddetail.LodSampler;
import dev.robin.loddetail.client.Layers;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;

public class LodDetailClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Cfg.load();

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> LodStore.loadFor(client));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> LodStore.save());
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> LodStore.save());

        ClientChunkEvents.CHUNK_LOAD.register((world, chunk) -> {
            if (world.getRegistryKey() != World.OVERWORLD) return;
            int cx = chunk.getPos().x, cz = chunk.getPos().z;
            LodSampler.Out o = LodSampler.fromChunk(chunk, world, cx, cz);
            LodStore.put(cx, cz, o);
        });

        WorldRenderEvents.AFTER_ENTITIES.register(LodRenderer::render);
    }
}