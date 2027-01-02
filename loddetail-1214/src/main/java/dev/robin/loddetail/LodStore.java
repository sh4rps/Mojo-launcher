package dev.robin.loddetail;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtList;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;

public final class LodStore {
    public static final class Cell {
        public final short[] h = new short[4];
        public final int[] c = new int[4];
        public boolean real = true;
    }

    private static final java.util.concurrent.ConcurrentHashMap<Long, Cell> MAP = new java.util.concurrent.ConcurrentHashMap<>();

    private LodStore() { }

    public static void put(int cx, int cz, LodSampler.Out o) {
        Cell cell = new Cell();
        System.arraycopy(o.h, 0, cell.h, 0, 4);
        System.arraycopy(o.c, 0, cell.c, 0, 4);
        cell.real = true;
        MAP.put(ChunkPos.toLong(cx, cz), cell);
    }

    public static Cell get(int cx, int cz) {
        return MAP.get(ChunkPos.toLong(cx, cz));
    }

    public static void loadFor(MinecraftClient client) {
        ClientWorld w = client.world;
        if (w == null) return;
        Path f = FabricLoader.getInstance().getConfigDir().resolve("loddetail_cache.nbt");
        if (!Files.exists(f)) return;
        try (InputStream in = Files.newInputStream(f)) {
            NbtCompound root = NbtIo.readCompound(new java.io.DataInputStream(in));
            NbtList list = root.getList("cells", 10);
            for (int i = 0; i < list.size(); i++) {
                NbtCompound c = list.getCompound(i);
                int cx = c.getInt("cx"), cz = c.getInt("cz");
                Cell cell = new Cell();
                for (int k = 0; k < 4; k++) {
                    cell.h[k] = c.getShort("h" + k);
                    cell.c[k] = c.getInt("c" + k);
                }
                MAP.put(ChunkPos.toLong(cx, cz), cell);
            }
        } catch (IOException ignored) { }
    }

    public static void save() {
        try {
            Path f = FabricLoader.getInstance().getConfigDir().resolve("loddetail_cache.nbt");
            NbtCompound root = new NbtCompound();
            NbtList list = new NbtList();
            for (var e : MAP.entrySet()) {
                long key = e.getKey();
                int cx = ChunkPos.getPackedX(key), cz = ChunkPos.getPackedZ(key);
                Cell cell = e.getValue();
                NbtCompound c = new NbtCompound();
                c.putInt("cx", cx);
                c.putInt("cz", cz);
                for (int k = 0; k < 4; k++) {
                    c.putShort("h" + k, cell.h[k]);
                    c.putInt("c" + k, cell.c[k]);
                }
                list.add(c);
            }
            root.put("cells", list);
            try (OutputStream out = Files.newOutputStream(f)) {
                NbtIo.writeCompound(root, new java.io.DataOutputStream(out));
            }
        } catch (Exception ignored) { }
    }

    public static int size() { return MAP.size(); }
}