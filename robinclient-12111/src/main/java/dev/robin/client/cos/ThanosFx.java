package dev.robin.client.cos;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

import java.util.Random;

/** Golden Infinity-gauntlet style glove on ONE hand, with six glowing, pulsing stones (orange, red, blue, purple, yellow, green). */
public final class ThanosFx {
    private static final Identifier ID = Identifier.of("robincosmetics", "gauntlet");
    private static final int FULL_LIGHT = 15728880;
    private static final int[] STONES = {0xFF8A1E, 0xE02020, 0x2A8CFF, 0x9A3CFF, 0xFFE81E, 0x2ADB4A};
    private static final int[] STONE_U = {0, 10, 20, 30, 40, 50};
    private static NativeImageBackedTexture tex;
    private static boolean failed;
    private static long last;
    private static final Random RND = new Random();
    private static Side left, right;

    private ThanosFx() { }

    /** One instance per hand: the render queue reads part values later, so hands must not share parts. */
    private static final class Side {
        final boolean isRight;
        final ModelPart gold, stones, shell, cuff, cap;
        final ModelPart[] st = new ModelPart[6];

        Side(boolean isRight) {
            this.isRight = isRight;
            ModelData g = new ModelData();
            ModelPartData gr = g.getRoot();
            gr.addChild("shell", ModelPartBuilder.create().uv(0, 0).cuboid(-2.5f, -3.5f, -2.5f, 5f, 7f, 5f, new Dilation(0.25f)), ModelTransform.NONE);
            gr.addChild("cuff", ModelPartBuilder.create().uv(24, 0).cuboid(-3.3f, -0.5f, -3.3f, 6.6f, 1f, 6.6f), ModelTransform.NONE);
            gr.addChild("cap", ModelPartBuilder.create().uv(0, 14).cuboid(-2.7f, -0.6f, -2.7f, 5.4f, 1.2f, 5.4f), ModelTransform.NONE);
            gold = TexturedModelData.of(g, 64, 32).createModel();
            shell = gold.getChild("shell"); cuff = gold.getChild("cuff"); cap = gold.getChild("cap");

            ModelData s = new ModelData();
            ModelPartData sr = s.getRoot();
            for (int i = 0; i < 4; i++) sr.addChild("s" + i, ModelPartBuilder.create().uv(STONE_U[i], 24).cuboid(-0.5f, -0.55f, -0.55f, 1f, 1.1f, 1.1f), ModelTransform.NONE);
            sr.addChild("s4", ModelPartBuilder.create().uv(STONE_U[4], 24).cuboid(-0.5f, -1.5f, -1.5f, 1f, 3f, 3f), ModelTransform.NONE);
            sr.addChild("s5", ModelPartBuilder.create().uv(STONE_U[5], 24).cuboid(-0.5f, -0.8f, -0.8f, 1f, 1.6f, 1.6f), ModelTransform.NONE);
            stones = TexturedModelData.of(s, 64, 32).createModel();
            for (int i = 0; i < 6; i++) st[i] = stones.getChild("s" + i);
        }

        void update(boolean slim) {
            float sgn = isRight ? -1f : 1f;                  // outward side of the arm
            float cx = sgn * (slim ? 0.5f : 1f);              // arm centre relative to the shoulder pivot
            float xs = slim ? 0.85f : 1f;
            shell.setOrigin(cx, 6.9f, 0f); shell.xScale = xs;
            cuff.setOrigin(cx, 3.2f, 0f); cuff.xScale = xs;
            cap.setOrigin(cx, 10.5f, 0f); cap.xScale = xs;
            float face = cx + sgn * (2.75f * xs + 0.12f);     // on the outer face (back of the hand)
            float[] zs = {-1.8f, -0.6f, 0.6f, 1.8f};
            for (int i = 0; i < 4; i++) st[i].setOrigin(face, 9.1f, zs[i]);
            st[4].setOrigin(face, 6.4f, 0f);
            st[5].setOrigin(cx, 7.6f, -2.87f); st[5].yaw = (float) (Math.PI / 2);   // thumb side, faces forward
        }
    }

    private static void ensure() {
        if (tex != null || failed) return;
        try {
            tex = new NativeImageBackedTexture("robincosmetics_gauntlet", 64, 32, true);
            MinecraftClient.getInstance().getTextureManager().registerTexture(ID, tex);
            left = new Side(false); right = new Side(true);
            paint(); tex.upload();
        } catch (Throwable t) { failed = true; t.printStackTrace(); }
    }

    private static int hash(int x, int y) { int h = x * 374761393 + y * 668265263; h = (h ^ (h >>> 13)) * 1274126177; return h ^ (h >>> 16); }

    private static void gold(NativeImage img, int x0, int y0, int w, int h) {
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int n = hash(x + x0, y + y0) & 7;
            int c = n == 0 ? 0x8E6F17 : n < 3 ? 0xB8921F : n < 7 ? 0xC9A227 : 0xE3C25A;
            if (y % 6 == 5) c = 0x8E6F17;                      // panel lines
            img.setColorArgb(x0 + x, y0 + y, 0xFF000000 | c);
        }
    }

    private static void paint() {
        NativeImage img = tex.getImage();
        if (img == null) return;
        for (int y = 0; y < 32; y++) for (int x = 0; x < 64; x++) img.setColorArgb(x, y, 0);
        gold(img, 0, 0, 20, 12); gold(img, 24, 0, 28, 9); gold(img, 0, 14, 23, 8);
        double time = System.currentTimeMillis();
        for (int i = 0; i < 6; i++) {
            double b = 0.68 + 0.32 * Math.sin(time * 0.005 + i * 1.1);       // each stone pulses on its own beat
            int base = STONES[i];
            for (int y = 0; y < 6; y++) for (int x = 0; x < 8; x++) {
                double k = b + (RND.nextInt(12) == 0 ? 0.25 : 0);              // little sparkles
                int r = (int) Math.min(255, ((base >> 16) & 255) * k + (k > 1 ? 60 : 0)), g = (int) Math.min(255, ((base >> 8) & 255) * k + (k > 1 ? 60 : 0)),
                        bl = (int) Math.min(255, (base & 255) * k + (k > 1 ? 60 : 0));
                img.setColorArgb(STONE_U[i] + x, 24 + y, 0xFF000000 | (r << 16) | (g << 8) | bl);
            }
        }
    }

    private static void animate() {
        long now = System.currentTimeMillis();
        if (now - last < 80 || tex == null || failed) return;
        last = now;
        try { paint(); tex.upload(); } catch (Throwable t) { failed = true; t.printStackTrace(); }
    }

    public static void draw(MatrixStack ms, OrderedRenderCommandQueue queue, ModelPart arm, boolean isRight, boolean slim, int light) {
        if (Cfg.thanos == 0 || (isRight ? Cfg.thanos != 2 : Cfg.thanos != 1)) return;
        ensure();
        if (failed || tex == null) return;
        animate();
        Side s = isRight ? right : left;
        s.update(slim);
        ms.push();
        arm.applyTransform(ms);
        queue.submitModelPart(s.gold, ms, RenderLayers.entityCutout(ID), light, OverlayTexture.DEFAULT_UV, null);
        queue.submitModelPart(s.stones, ms, RenderLayers.entityTranslucentEmissive(ID), FULL_LIGHT, OverlayTexture.DEFAULT_UV, null);
        ms.pop();
    }
}
