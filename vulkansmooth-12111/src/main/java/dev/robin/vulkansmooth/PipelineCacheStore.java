package dev.robin.vulkansmooth;

import net.fabricmc.loader.api.FabricLoader;
import net.vulkanmod.vulkan.Vulkan;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkPhysicalDeviceProperties;
import org.lwjgl.vulkan.VkPipelineCacheCreateInfo;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.util.zip.CRC32;

import static org.lwjgl.vulkan.VK10.*;

/** Keeps the Vulkan pipeline cache on disk so shaders are not compiled again on every start (compiling = stutter). */
public final class PipelineCacheStore {
    private PipelineCacheStore() { }
    private static final int MAGIC = 0x56535043; // VSPC
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("vulkansmooth").resolve("pipeline_cache.bin");
    private static volatile long handle = 0;
    private static volatile boolean threadStarted = false;

    private static int[] ids(VkDevice dev) {
        try (MemoryStack st = MemoryStack.stackPush()) {
            VkPhysicalDeviceProperties p = VkPhysicalDeviceProperties.malloc(st);
            vkGetPhysicalDeviceProperties(dev.getPhysicalDevice(), p);
            return new int[]{p.vendorID(), p.deviceID(), p.driverVersion()};
        }
    }

    /** Returns a cache handle (loaded from disk when valid), or 0 to let VulkanMod create its own. */
    public static long create() {
        if (!Smooth.pipelineCache) return 0;
        try {
            VkDevice dev = Vulkan.getVkDevice();
            byte[] data = readValid(ids(dev));
            long h;
            try (MemoryStack st = MemoryStack.stackPush()) {
                VkPipelineCacheCreateInfo ci = VkPipelineCacheCreateInfo.calloc(st);
                ci.sType(VK_STRUCTURE_TYPE_PIPELINE_CACHE_CREATE_INFO);
                ByteBuffer buf = null;
                if (data != null) { buf = MemoryUtil.memAlloc(data.length); buf.put(data).flip(); ci.pInitialData(buf); }
                try {
                    var pc = st.mallocLong(1);
                    if (vkCreatePipelineCache(dev, ci, null, pc) != VK_SUCCESS) { Smooth.log("pipeline cache create failed, using default"); return 0; }
                    h = pc.get(0);
                } finally { if (buf != null) MemoryUtil.memFree(buf); }
            }
            handle = h;
            Smooth.log(data != null ? "pipeline cache loaded from disk (" + data.length / 1024 + " KB)" : "no saved pipeline cache yet (first start compiles shaders, later starts reuse them)");
            startSaver();
            return h;
        } catch (Throwable t) {
            Smooth.log("pipeline cache load error: " + t);
            return 0;
        }
    }

    private static byte[] readValid(int[] id) {
        try {
            if (!Files.exists(FILE)) return null;
            byte[] all = Files.readAllBytes(FILE);
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(all));
            if (in.readInt() != MAGIC) return null;
            if (in.readInt() != id[0] || in.readInt() != id[1] || in.readInt() != id[2]) { Smooth.log("pipeline cache is from another GPU/driver, ignored"); return null; }
            int len = in.readInt();
            if (len <= 0 || len > all.length) return null;
            byte[] d = new byte[len]; in.readFully(d);
            long crc = in.readLong();
            CRC32 c = new CRC32(); c.update(d);
            if (c.getValue() != crc) { Smooth.log("pipeline cache file is damaged, ignored"); return null; }
            return d;
        } catch (Throwable t) { return null; }
    }

    public static synchronized void save() {
        long h = handle;
        if (h == 0 || !Smooth.pipelineCache) return;
        try {
            VkDevice dev = Vulkan.getVkDevice();
            byte[] d;
            try (MemoryStack st = MemoryStack.stackPush()) {
                PointerBuffer sz = st.mallocPointer(1);
                if (vkGetPipelineCacheData(dev, h, sz, null) != VK_SUCCESS) return;
                int n = (int) sz.get(0);
                if (n <= 32) return;
                ByteBuffer buf = MemoryUtil.memAlloc(n);
                try {
                    sz.put(0, n);
                    if (vkGetPipelineCacheData(dev, h, sz, buf) != VK_SUCCESS) return;
                    d = new byte[(int) sz.get(0)]; buf.get(d);
                } finally { MemoryUtil.memFree(buf); }
            }
            int[] id = ids(dev);
            CRC32 c = new CRC32(); c.update(d);
            ByteArrayOutputStream bo = new ByteArrayOutputStream(d.length + 64);
            DataOutputStream out = new DataOutputStream(bo);
            out.writeInt(MAGIC); out.writeInt(id[0]); out.writeInt(id[1]); out.writeInt(id[2]); out.writeInt(d.length); out.write(d); out.writeLong(c.getValue());
            Files.createDirectories(FILE.getParent());
            Path tmp = FILE.resolveSibling("pipeline_cache.tmp");
            Files.write(tmp, bo.toByteArray());
            Files.move(tmp, FILE, StandardCopyOption.REPLACE_EXISTING);
            Smooth.log("pipeline cache saved (" + d.length / 1024 + " KB)");
        } catch (Throwable t) { Smooth.log("pipeline cache save error: " + t); }
    }

    /** Save every few minutes too, in case the launcher kills the game without a clean exit. */
    private static void startSaver() {
        if (threadStarted) return; threadStarted = true;
        Thread t = new Thread(() -> {
            while (true) {
                try { Thread.sleep(180_000); } catch (InterruptedException e) { return; }
                save();
            }
        }, "vulkansmooth-cache-saver");
        t.setDaemon(true); t.start();
    }
}
