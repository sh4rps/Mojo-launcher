package dev.robin.loddetail.mixin;

import dev.robin.loddetail.Cfg;
import dev.robin.loddetail.LodDetailMixinPlugin;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.chunk.ChunkBuilder;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChunkBuilder.BuiltChunk.class)
public class VanillaChunkCullMixin {
    @Inject(method = "getData", at = @At("RETURN"), cancellable = true)
    private void onGetData(CallbackInfoReturnable<ChunkBuilder.ChunkData> cir) {
        if (LodDetailMixinPlugin.sodiumPresent) return;
        ChunkBuilder.BuiltChunk self = (ChunkBuilder.BuiltChunk) (Object) this;
        BlockPos origin = self.getOrigin();
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;
        double dx = origin.getX() + 8 - client.player.getX();
        double dz = origin.getZ() + 8 - client.player.getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        if (dist > Cfg.detailDistance * 16.0) {
            cir.setReturnValue(ChunkBuilder.ChunkData.EMPTY);
        }
    }
}