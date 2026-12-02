package net.vulkanmod.compat;

import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.CachedOrthoProjectionMatrixBuffer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.joml.Matrix4fStack;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Draws Flashback's Dear ImGui editor through Minecraft's (Vulkan-backed) Blaze3D API instead of raw OpenGL.
 * ImGui classes live in Flashback's jar, so everything about them is accessed by reflection.
 * Only the font atlas texture is supported (the editor uses nothing else except the export thumbnail).
 */
public final class FlashbackVkImGui {
    private static final Logger LOG = LogManager.getLogger("VulkanMod");
    private static final Identifier FONT_ID = Identifier.fromNamespaceAndPath("vulkanmod", "flashback_imgui_font");
    private static final long FONT_TEX_ID = 1L;

    private static boolean broken;
    private static boolean reflReady;
    private static DynamicTexture fontTexture;
    private static RenderType fontType;
    private static CachedOrthoProjectionMatrixBuffer projection;

    // reflection handles
    private static Class<?> cDrawData, cVec4, cReplayUI, cFontAtlas, cImInt;
    private static Method mDispW, mDispH, mScaleX, mScaleY, mPosX, mPosY, mListCount, mVtx, mIdx, mCmdSize,
            mClip, mTexId, mElem, mIdxOff, mVtxOff, mSizeVert, mSizeIdx, mGetIO, mGetFonts, mGetTex, mSetTexId;
    private static Field fx, fy, fz, fw;
    private static Constructor<?> ctorVec4, ctorImInt;
    private static Method mImIntGet;

    private FlashbackVkImGui() {}

    private static Class<?> imgui(String simple) throws ClassNotFoundException {
        try { return Class.forName("imgui.moulberry90." + simple); }
        catch (ClassNotFoundException e) { return Class.forName("imgui." + simple); }
    }

    private static Method find(Class<?> c, String name, int params) {
        for (Method m : c.getMethods()) if (m.getName().equals(name) && m.getParameterCount() == params) return m;
        throw new IllegalStateException("missing " + c.getSimpleName() + "." + name + "/" + params);
    }

    private static void initRefl() throws Exception {
        if (reflReady) return;
        cDrawData = imgui("ImDrawData");
        cVec4 = imgui("ImVec4");
        cFontAtlas = imgui("ImFontAtlas");
        cImInt = imgui("type.ImInt");
        cReplayUI = Class.forName("com.moulberry.flashback.editor.ui.ReplayUI");
        mDispW = find(cDrawData, "getDisplaySizeX", 0); mDispH = find(cDrawData, "getDisplaySizeY", 0);
        mScaleX = find(cDrawData, "getFramebufferScaleX", 0); mScaleY = find(cDrawData, "getFramebufferScaleY", 0);
        mPosX = find(cDrawData, "getDisplayPosX", 0); mPosY = find(cDrawData, "getDisplayPosY", 0);
        mListCount = find(cDrawData, "getCmdListsCount", 0);
        mVtx = find(cDrawData, "getCmdListVtxBufferData", 1); mIdx = find(cDrawData, "getCmdListIdxBufferData", 1);
        mCmdSize = find(cDrawData, "getCmdListCmdBufferSize", 1);
        mClip = find(cDrawData, "getCmdListCmdBufferClipRect", 3);
        mTexId = find(cDrawData, "getCmdListCmdBufferTextureId", 2);
        mElem = find(cDrawData, "getCmdListCmdBufferElemCount", 2);
        mIdxOff = find(cDrawData, "getCmdListCmdBufferIdxOffset", 2);
        mVtxOff = find(cDrawData, "getCmdListCmdBufferVtxOffset", 2);
        mSizeVert = find(cDrawData, "sizeOfImDrawVert", 0); mSizeIdx = find(cDrawData, "sizeOfImDrawIdx", 0);
        ctorVec4 = cVec4.getConstructor();
        fx = cVec4.getField("x"); fy = cVec4.getField("y"); fz = cVec4.getField("z"); fw = cVec4.getField("w");
        mGetIO = find(cReplayUI, "getIO", 0);
        mGetFonts = find(mGetIO.getReturnType(), "getFonts", 0);
        ctorImInt = cImInt.getConstructor();
        mImIntGet = find(cImInt, "get", 0);
        mGetTex = find(cFontAtlas, "getTexDataAsRGBA32", 2);
        mSetTexId = find(cFontAtlas, "setTexID", 1);
        reflReady = true;
    }

    private static boolean ensureTypes() {
        if (fontType != null) return true;
        RenderSetup setup = RenderSetup.builder(RenderPipelines.GUI_TEXTURED)
                .withTexture("Sampler0", FONT_ID)
                .createRenderSetup();
        fontType = RenderType.create("vulkanmod_flashback_imgui", setup);
        projection = new CachedOrthoProjectionMatrixBuffer("flashback imgui", 1000.0F, 21000.0F, true);
        return true;
    }

    /** Called from the (mixin-cancelled) CustomImGuiImplGl3.updateFontsTexture(). */
    public static void updateFonts() {
        if (broken) return;
        try {
            initRefl();
            Object io = mGetIO.invoke(null);
            Object atlas = mGetFonts.invoke(io);
            Object w = ctorImInt.newInstance(), h = ctorImInt.newInstance();
            ByteBuffer src = (ByteBuffer) mGetTex.invoke(atlas, w, h);
            int width = (int) mImIntGet.invoke(w), height = (int) mImIntGet.invoke(h);

            NativeImage img = new NativeImage(width, height, false);
            ByteBuffer b = src.duplicate().order(ByteOrder.nativeOrder());
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int o = (y * width + x) * 4;
                    int r = b.get(o) & 0xFF, g = b.get(o + 1) & 0xFF, bl = b.get(o + 2) & 0xFF, a = b.get(o + 3) & 0xFF;
                    img.setPixelABGR(x, y, (a << 24) | (bl << 16) | (g << 8) | r);
                }
            }
            if (fontTexture != null) {
                Minecraft.getInstance().getTextureManager().release(FONT_ID);
            }
            fontTexture = new DynamicTexture(() -> "Flashback ImGui font", img);
            Minecraft.getInstance().getTextureManager().register(FONT_ID, fontTexture);
            ensureTypes();

            LOG.info("[compat] Flashback Vulkan ImGui: font atlas " + width + "x" + height + " uploaded");
            Class<?> p = mSetTexId.getParameterTypes()[0];
            mSetTexId.invoke(atlas, p == long.class ? (Object) FONT_TEX_ID : (Object) (int) FONT_TEX_ID);
        } catch (Throwable t) {
            fail("font upload", t);
        }
    }

    private static boolean loggedFirst, loggedDraw;
    private static int lazyTries;

    public static void render(Object drawData) {
        if (broken) return;
        if (fontTexture == null) {
            // Flashback may have built its fonts before our hook ran: build the texture now
            if (lazyTries++ < 5) updateFonts();
            if (fontTexture == null) return;
        }
        try {
            initRefl();
            int listCount = (int) mListCount.invoke(drawData);
            float dw = (float) mDispW.invoke(drawData), dh = (float) mDispH.invoke(drawData);
            float sx = (float) mScaleX.invoke(drawData), sy = (float) mScaleY.invoke(drawData);
            float ox = (float) mPosX.invoke(drawData), oy = (float) mPosY.invoke(drawData);
            int fbW = (int) (dw * sx), fbH = (int) (dh * sy);
            if (!loggedFirst) {
                loggedFirst = true;
                LOG.info("[compat] Flashback Vulkan ImGui: first render call, lists=" + listCount + " display=" + dw + "x" + dh + " scale=" + sx + "x" + sy);
            }
            if (fbW <= 0 || fbH <= 0 || listCount <= 0) return;
            int vertSize = (int) mSizeVert.invoke(null), idxSize = (int) mSizeIdx.invoke(null);

            // Projection: ImGui framebuffer pixels, y down (same convention as the vanilla GUI)
            GpuBufferSlice oldProj = RenderSystem.getProjectionMatrixBuffer();
            ProjectionType oldType = RenderSystem.getProjectionType();
            RenderSystem.setProjectionMatrix(projection.getBuffer(fbW, fbH), ProjectionType.ORTHOGRAPHIC);
            Matrix4fStack mv = RenderSystem.getModelViewStack();
            mv.pushMatrix();
            mv.identity();
            mv.translate(0.0F, 0.0F, -11000.0F);

            Object clip = ctorVec4.newInstance();
            try {
                for (int n = 0; n < listCount; n++) {
                    ByteBuffer vtx = ((ByteBuffer) mVtx.invoke(drawData, n)).duplicate().order(ByteOrder.nativeOrder());
                    ByteBuffer idx = ((ByteBuffer) mIdx.invoke(drawData, n)).duplicate().order(ByteOrder.nativeOrder());
                    int cmds = (int) mCmdSize.invoke(drawData, n);
                    for (int c = 0; c < cmds; c++) {
                        long tex = ((Number) mTexId.invoke(drawData, n, c)).longValue();
                        if (tex != FONT_TEX_ID) continue; // only the font atlas is supported

                        mClip.invoke(drawData, clip, n, c);
                        float cx0 = ((float) fx.get(clip) - ox) * sx, cy0 = ((float) fy.get(clip) - oy) * sy;
                        float cx1 = ((float) fz.get(clip) - ox) * sx, cy1 = ((float) fw.get(clip) - oy) * sy;
                        int x0 = Math.max((int) cx0, 0), y0 = Math.max((int) cy0, 0);
                        int x1 = Math.min((int) cx1, fbW), y1 = Math.min((int) cy1, fbH);
                        if (x1 <= x0 || y1 <= y0) continue;

                        int elems = (int) mElem.invoke(drawData, n, c);
                        int idxOff = (int) mIdxOff.invoke(drawData, n, c);
                        int vtxOff = (int) mVtxOff.invoke(drawData, n, c);
                        int tris = elems / 3;
                        if (tris <= 0) continue;

                        try (ByteBufferBuilder bytes = new ByteBufferBuilder(tris * 4 * 24 + 64)) {
                            BufferBuilder bb = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                            for (int t = 0; t < tris; t++) {
                                int i0 = readIdx(idx, (idxOff + t * 3) * idxSize, idxSize) + vtxOff;
                                int i1 = readIdx(idx, (idxOff + t * 3 + 1) * idxSize, idxSize) + vtxOff;
                                int i2 = readIdx(idx, (idxOff + t * 3 + 2) * idxSize, idxSize) + vtxOff;
                                // triangle -> degenerate quad (a,b,c,c)
                                put(bb, vtx, i0 * vertSize, sx, sy, ox, oy);
                                put(bb, vtx, i1 * vertSize, sx, sy, ox, oy);
                                put(bb, vtx, i2 * vertSize, sx, sy, ox, oy);
                                put(bb, vtx, i2 * vertSize, sx, sy, ox, oy);
                            }
                            MeshData mesh = bb.build();
                            if (mesh == null) continue;
                            RenderSystem.enableScissorForRenderTypeDraws(x0, fbH - y1, x1 - x0, y1 - y0);
                            fontType.draw(mesh);
                            if (!loggedDraw) { loggedDraw = true; LOG.info("[compat] Flashback Vulkan ImGui: first draw ok (" + tris + " tris)"); }
                        } finally {
                            RenderSystem.disableScissorForRenderTypeDraws();
                        }
                    }
                }
            } finally {
                mv.popMatrix();
                RenderSystem.setProjectionMatrix(oldProj, oldType);
            }
        } catch (Throwable t) {
            fail("render", t);
        }
    }

    private static int readIdx(ByteBuffer b, int off, int size) {
        return size == 2 ? (b.getShort(off) & 0xFFFF) : b.getInt(off);
    }

    private static void put(BufferBuilder bb, ByteBuffer v, int off, float sx, float sy, float ox, float oy) {
        float x = (v.getFloat(off) - ox) * sx, y = (v.getFloat(off + 4) - oy) * sy;
        float u = v.getFloat(off + 8), vv = v.getFloat(off + 12);
        int c = v.getInt(off + 16); // memory order R,G,B,A
        int argb = (c & 0xFF00FF00) | ((c & 0xFF) << 16) | ((c >>> 16) & 0xFF);
        bb.addVertex(x, y, 0.0F).setUv(u, vv).setColor(argb);
    }

    private static void fail(String what, Throwable t) {
        broken = true;
        LOG.error("[compat] Flashback Vulkan ImGui backend failed at " + what + "; editor UI disabled", t);
    }
}
