package dev.robin.lighting;

import net.minecraft.block.BlockState;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockRenderView;
import net.minecraft.world.LightType;
import org.joml.Vector3fc;

/** Cheap per-vertex light/AO for the vanilla flat (smooth lighting OFF) path. */
public final class FakeSmooth {
    private FakeSmooth() { }

    private static final ThreadLocal<BlockPos.Mutable> TMP = ThreadLocal.withInitial(BlockPos.Mutable::new);

    public static void apply(BlockRenderView w, BlockState state, BlockPos pos, BakedQuad q, float[] fs, int[] is) {
        Direction f = q.face();
        Direction.Axis ax = f.getAxis();
        // base block: neighbour in face direction when the quad lies on the block border, else the block itself
        Vector3fc p0 = q.getPosition(0);
        float c = ax == Direction.Axis.X ? p0.x() : ax == Direction.Axis.Y ? p0.y() : p0.z();
        boolean border = f.getDirection() == Direction.AxisDirection.POSITIVE ? c >= 0.999f : c <= 0.001f;
        BlockPos base = border ? pos.offset(f) : pos;
        int bx = base.getX(), by = base.getY(), bz = base.getZ();
        int centerLight = is[0];
        float faceShade = fs[0];
        float strength = Cfg.strength / 100f;
        BlockPos.Mutable m = TMP.get();

        for (int i = 0; i < 4; i++) {
            Vector3fc v = q.getPosition(i);
            int su, sv; int ux = 0, uy = 0, uz = 0, vx = 0, vy = 0, vz = 0;
            switch (ax) {
                case Y -> { su = v.x() > 0.5f ? 1 : -1; sv = v.z() > 0.5f ? 1 : -1; ux = su; vz = sv; }
                case X -> { su = v.y() > 0.5f ? 1 : -1; sv = v.z() > 0.5f ? 1 : -1; uy = su; vz = sv; }
                default -> { su = v.x() > 0.5f ? 1 : -1; sv = v.y() > 0.5f ? 1 : -1; ux = su; vy = sv; }
            }
            // sample A (along u), B (along v), D (diagonal)
            m.set(bx + ux, by + uy, bz + uz);
            BlockState sa = w.getBlockState(m);
            boolean oa = sa.isOpaqueFullCube();
            int la = oa ? centerLight : raw(w, m);
            float aa = sa.getAmbientOcclusionLightLevel(w, m);
            m.set(bx + vx, by + vy, bz + vz);
            BlockState sb = w.getBlockState(m);
            boolean ob = sb.isOpaqueFullCube();
            int lb = ob ? centerLight : raw(w, m);
            float ab = sb.getAmbientOcclusionLightLevel(w, m);
            int ld; float ad;
            if (oa && ob) { ld = centerLight; ad = Math.min(aa, ab); }
            else {
                m.set(bx + ux + vx, by + uy + vy, bz + uz + vz);
                BlockState sd = w.getBlockState(m);
                ld = sd.isOpaqueFullCube() ? centerLight : raw(w, m);
                ad = sd.getAmbientOcclusionLightLevel(w, m);
            }
            float ac = 1.0f; // centre block (the air we look into) is not occluding
            float ao = (ac + aa + ab + ad) / 4.0f;
            ao = 1.0f - (1.0f - ao) * strength;
            int blk = (((centerLight & 0xFFFF) + (la & 0xFFFF) + (lb & 0xFFFF) + (ld & 0xFFFF)) >> 2) & 0xFFFF;
            int sky = ((((centerLight >> 16) & 0xFFFF) + ((la >> 16) & 0xFFFF) + ((lb >> 16) & 0xFFFF) + ((ld >> 16) & 0xFFFF)) >> 2) & 0xFFFF;
            is[i] = blk | (sky << 16);
            fs[i] = faceShade * ao;
        }
    }

    private static int raw(BlockRenderView w, BlockPos p) {
        int b = w.getLightLevel(LightType.BLOCK, p);
        int s = w.getLightLevel(LightType.SKY, p);
        return (b << 4) | (s << 20);
    }
}
