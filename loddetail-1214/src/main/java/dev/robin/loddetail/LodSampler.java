package dev.robin.loddetail;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.MapColor;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;

public final class LodSampler {
    public static final class Out {
        public final short[] h = new short[4];
        public final int[] c = new int[4];
    }

    private LodSampler() { }

    public static Out fromChunk(Chunk chunk, World world, int cx, int cz) {
        Out o = new Out();
        Heightmap hm = chunk.getHeightmap(Heightmap.Type.MOTION_BLOCKING);
        int bottom = world.getBottomY();
        for (int i = 0; i < 4; i++) {
            int lx = (i & 1) * 8 + 4, lz = (i >> 1) * 8 + 4;
            int h = hm.get(lx, lz);
            if (h <= bottom) h = world.getSeaLevel();
            BlockPos pos = new BlockPos(cx * 16 + lx, h - 1, cz * 16 + lz);
            BlockState st = chunk.getBlockState(pos);
            Biome b = world.getBiome(pos).value();
            o.h[i] = (short) h;
            o.c[i] = realColor(st, world, pos, b);
        }
        return o;
    }

    private static int realColor(BlockState st, World w, BlockPos pos, Biome b) {
        if (st.getFluidState().isIn(FluidTags.WATER)) return b.getWaterColor();
        if (st.isOf(Blocks.GRASS_BLOCK)) return b.getGrassColorAt(pos.getX(), pos.getZ());
        if (st.isIn(BlockTags.LEAVES)) return b.getFoliageColor();
        if (st.isOf(Blocks.SNOW) || st.isOf(Blocks.SNOW_BLOCK) || st.isOf(Blocks.POWDER_SNOW)) return 0xF2F6F8;
        MapColor mc = st.getMapColor(w, pos);
        if (mc == MapColor.CLEAR) return 0x7F7F7F;
        return mc.color;
    }
}