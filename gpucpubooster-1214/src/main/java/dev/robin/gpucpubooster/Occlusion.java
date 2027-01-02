package dev.robin.gpucpubooster;

import net.minecraft.block.ShapeContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Block-occlusion tests used by the culling mixins. Everything here runs on the render thread.
 *
 * A point is "blocked" when a solid-block ray from the camera to that point hits a block.
 * Players/entities are hidden only when every sample ray is blocked; chunk sections are hidden
 * only when all 27 sample points of the 16x16x16 section are blocked.
 */
public final class Occlusion {
    // entity result cache: entity -> last camera/entity position and result
    private static final Map<Entity, EntCache> ENTITY_CACHE = new WeakHashMap<>();
    // chunk section result cache, cleared when the camera moves or after a short time
    private static final Map<Long, Boolean> SECTION_CACHE = new HashMap<>();
    private static World lastSectionWorld;
    private static Vec3d lastSectionCam;
    private static long lastSectionTime;

    private static final long ENTITY_CACHE_NS = 100_000_000L;   // 100 ms
    private static final long SECTION_CACHE_NS = 400_000_000L;  // 400 ms

    private Occlusion() {
    }

    private static final class EntCache {
        Vec3d cam;
        Vec3d pos;
        long time;
        boolean hidden;
    }

    private static boolean blocked(World world, Vec3d from, Vec3d to) {
        try {
            BlockHitResult hit = world.raycast(new RaycastContext(from, to,
                    RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, ShapeContext.absent()));
            return hit.getType() != HitResult.Type.MISS;
        } catch (Throwable ignored) {
            // any problem means "not blocked", so nothing is hidden by mistake
            return false;
        }
    }

    /** True when this entity is completely behind solid blocks and should not be drawn. */
    public static boolean entityHidden(Entity e, World world) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || world == null || e == null || mc.player == null) return false;
        if (mc.gameRenderer == null || mc.gameRenderer.getCamera() == null) return false;
        if (e == mc.player || e == mc.getCameraEntity()) return false;
        if (e.getWorld() != mc.world) return false;
        // keep riders, vehicles and glowing/outlined entities visible
        if (e.hasVehicle() || e.hasPassengers() || e.isGlowing()) return false;
        Vec3d cam = mc.gameRenderer.getCamera().getPos();
        Vec3d pos = e.getPos();
        long now = System.nanoTime();
        EntCache c = ENTITY_CACHE.get(e);
        if (c != null && now - c.time < ENTITY_CACHE_NS
                && c.cam.squaredDistanceTo(cam) < 1.0 && c.pos.squaredDistanceTo(pos) < 0.5) {
            return c.hidden;
        }
        boolean hidden = computeEntityHidden(world, cam, e);
        if (c == null) {
            if (ENTITY_CACHE.size() > 4096) ENTITY_CACHE.clear();
            c = new EntCache();
            ENTITY_CACHE.put(e, c);
        }
        c.cam = cam;
        c.pos = pos;
        c.time = now;
        c.hidden = hidden;
        return hidden;
    }

    private static boolean computeEntityHidden(World world, Vec3d cam, Entity e) {
        Box box = e.getBoundingBox();
        if (box == null) return false;
        double cx = (box.minX + box.maxX) * 0.5;
        double cy = (box.minY + box.maxY) * 0.5;
        double cz = (box.minZ + box.maxZ) * 0.5;
        Vec3d center = new Vec3d(cx, cy, cz);
        // never cull something right next to the camera
        if (center.squaredDistanceTo(cam) < 16.0) return false;
        if (box.expand(0.5).contains(cam)) return false;
        Vec3d[] points = new Vec3d[] {
                center,
                new Vec3d(cx, box.maxY - 0.05, cz),
                new Vec3d(cx, box.minY + 0.05, cz),
                new Vec3d(box.minX + 0.1, cy, box.minZ + 0.1),
                new Vec3d(box.maxX - 0.1, cy, box.minZ + 0.1),
                new Vec3d(box.minX + 0.1, cy, box.maxZ - 0.1),
                new Vec3d(box.maxX - 0.1, cy, box.maxZ - 0.1)
        };
        for (Vec3d p : points) {
            if (!blocked(world, cam, p)) return false;
        }
        return true;
    }

    /** True when this 16x16x16 chunk section is completely behind solid blocks. */
    public static boolean sectionHidden(long sectionKey, BlockPos origin) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.world == null || mc.gameRenderer == null || mc.gameRenderer.getCamera() == null) {
            return false;
        }
        Vec3d cam = mc.gameRenderer.getCamera().getPos();
        long now = System.nanoTime();
        if (mc.world != lastSectionWorld || lastSectionCam == null
                || now - lastSectionTime > SECTION_CACHE_NS || cam.squaredDistanceTo(lastSectionCam) > 9.0) {
            SECTION_CACHE.clear();
            lastSectionWorld = mc.world;
            lastSectionCam = cam;
            lastSectionTime = now;
        }
        Boolean cached = SECTION_CACHE.get(sectionKey);
        if (cached != null) return cached;
        boolean hidden = computeSectionHidden(mc.world, cam, origin);
        SECTION_CACHE.put(sectionKey, hidden);
        return hidden;
    }

    private static boolean computeSectionHidden(World world, Vec3d cam, BlockPos o) {
        double minX = o.getX();
        double minY = o.getY();
        double minZ = o.getZ();
        double maxX = minX + 16.0;
        double maxY = minY + 16.0;
        double maxZ = minZ + 16.0;
        double cx = minX + 8.0;
        double cy = minY + 8.0;
        double cz = minZ + 8.0;
        // keep nearby sections always drawn
        if (cam.squaredDistanceTo(cx, cy, cz) < 900.0) return false; // < 30 blocks
        if (cam.x >= minX - 0.5 && cam.x <= maxX + 0.5
                && cam.y >= minY - 0.5 && cam.y <= maxY + 0.5
                && cam.z >= minZ - 0.5 && cam.z <= maxZ + 0.5) {
            return false;
        }
        // quick test: if the centre of the section is visible, keep it
        if (!blocked(world, cam, new Vec3d(cx, cy, cz))) return false;
        // then all 27 grid points of the section must be blocked
        double[] offs = {0.5, 8.0, 15.5};
        for (double dx : offs) {
            for (double dy : offs) {
                for (double dz : offs) {
                    if (dx == 8.0 && dy == 8.0 && dz == 8.0) continue;
                    if (!blocked(world, cam, new Vec3d(minX + dx, minY + dy, minZ + dz))) return false;
                }
            }
        }
        return true;
    }
}
