package dev.robin.client.cos;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

/** A 3D katana worn on the back (where the cape hangs), tilted. Red blade with a black jagged tip, gold guard and pommel. */
public final class KatanaFx {
    private static final Identifier ID = Identifier.of("robincosmetics", "katana");
    private static NativeImageBackedTexture tex;
    private static ModelPart root;
    private static boolean failed;

    private KatanaFx() { }

    private static final int RED = 0xC4151C, DARK = 0x7A0B10, LIGHT = 0xE23B3B, BLACK = 0x15151A, GREY = 0x3B3B44, GOLD = 0xE0A526, GOLD2 = 0xA8731A;
    public static final String[] STYLES = {"Crimson", "Violet", "Spirit"};
    private static int painted = -1;
    private static long last;

    private static void ensure() {
        if (root != null || failed) return;
        try {
            ModelData md = new ModelData();
            var r = md.getRoot();
            r.addChild("pommel", ModelPartBuilder.create().uv(10, 0).cuboid(-1.5f, -15f, -1.5f, 3f, 1f, 3f), ModelTransform.NONE);
            r.addChild("handle", ModelPartBuilder.create().uv(0, 0).cuboid(-1f, -14f, -1f, 2f, 7f, 2f), ModelTransform.NONE);
            r.addChild("guard", ModelPartBuilder.create().uv(24, 0).cuboid(-2f, -7f, -1.5f, 4f, 1f, 3f), ModelTransform.NONE);
            r.addChild("blade", ModelPartBuilder.create().uv(0, 12).cuboid(-0.5f, -6f, -1f, 1f, 14f, 2f), ModelTransform.NONE);
            r.addChild("tip", ModelPartBuilder.create().uv(8, 12).cuboid(-0.5f, 8f, -1f, 1f, 6f, 2f), ModelTransform.NONE);
            root = TexturedModelData.of(md, 64, 64).createModel();
            tex = new NativeImageBackedTexture("robincosmetics_katana", 64, 64, true);
            MinecraftClient.getInstance().getTextureManager().registerTexture(ID, tex);
            repaint();
        } catch (Throwable t) { failed = true; t.printStackTrace(); }
    }

    private static void repaint() {
        paint(Cfg.katanaStyle);
        painted = Cfg.katanaStyle;
        tex.upload();
    }

    private static void rect(NativeImage img, int x0, int y0, int w, int h, java.util.function.BiFunction<Integer, Integer, Integer> f) {
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) img.setColorArgb(x0 + x, y0 + y, 0xFF000000 | f.apply(x, y));
    }

    private static int hash(int x, int y, int z) { int h = x * 374761393 + y * 668265263 + z * 1274126177; h = (h ^ (h >>> 13)) * 1274126177; return h ^ (h >>> 16); }

    private static void paint(int style) {
        NativeImage img = tex.getImage();
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) img.setColorArgb(x, y, 0);
        if (style == 1) {            // Violet: purple blade fading to pale serrated tips, dark red wrapped handle, gold guard
            final int P = 0x8E2BD1, DP = 0x4B1380, LP = 0xC070F0, PALE = 0xEAD8F2;
            rect(img, 0, 0, 8, 9, (x, y) -> (x + y) % 3 == 0 ? 0x2A0810 : y % 2 == 0 ? 0x6A1626 : 0x4A0F1C);
            rect(img, 10, 0, 12, 4, (x, y) -> (x + y) % 3 == 0 ? GOLD2 : GOLD);
            rect(img, 24, 0, 14, 4, (x, y) -> (x + y) % 4 == 0 ? GOLD2 : 0xF0D060);
            rect(img, 0, 12, 6, 16, (x, y) -> (x == 2 || x == 5) && y > 1 ? LP : x == 1 || x == 4 ? DP : P);
            rect(img, 8, 12, 6, 8, (x, y) -> { int k = (x * 3 + y * 5) % 6; return y > 4 ? (k < 3 ? PALE : LP) : k < 2 ? PALE : k < 4 ? LP : P; });
        } else if (style == 2) {     // Spirit: dark teal blade full of animated cyan / green energy, black handle, ornate gold guard
            double t = System.currentTimeMillis() * 0.004;
            rect(img, 0, 0, 8, 9, (x, y) -> y % 4 == 0 ? GOLD : (x + y) % 2 == 0 ? 0x101820 : 0x1B2A34);
            rect(img, 10, 0, 12, 4, (x, y) -> (x + y) % 2 == 0 ? 0xF0D060 : GOLD2);
            rect(img, 24, 0, 14, 4, (x, y) -> (x + y) % 2 == 0 ? 0xF0D060 : (x % 3 == 0 ? 0xFFF3B0 : GOLD2));
            rect(img, 0, 12, 6, 16, (x, y) -> glow(x, y, t, false));
            rect(img, 8, 12, 6, 8, (x, y) -> glow(x + 7, y + 3, t, true));
        } else {                     // Crimson (default)
            rect(img, 0, 0, 8, 9, (x, y) -> y % 2 == 0 ? RED : DARK);
            rect(img, 10, 0, 12, 4, (x, y) -> (x + y) % 3 == 0 ? GOLD2 : GOLD);
            rect(img, 24, 0, 14, 4, (x, y) -> (x + y) % 4 == 0 ? GOLD2 : GOLD);
            rect(img, 0, 12, 6, 16, (x, y) -> (x == 2 || x == 5) && y > 1 ? LIGHT : y % 5 == 4 ? DARK : RED);
            rect(img, 8, 12, 6, 8, (x, y) -> { int k = (x * 3 + y * 5) % 7; return k < 3 ? BLACK : (x + y) % 4 == 0 ? GREY : k == 3 ? DARK : RED; });
        }
    }

    /** Animated energy: dark teal base with moving cyan / green streaks and bright glints. */
    private static int glow(int x, int y, double t, boolean tip) {
        double w = Math.sin(y * 0.9 - t * 3.0 + x * 1.7) * 0.5 + 0.5, v = Math.sin(y * 0.4 + t * 1.6 - x) * 0.5 + 0.5;
        int h = hash(x, y, (int) (t * 2.5));
        if ((h & 15) == 0) return 0xE8FFFF;                           // glint
        if (w > 0.78) return (h & 1) == 0 ? 0x2FE0E0 : 0x3CE0A0;
        if (w > 0.5 || (tip && v > 0.6)) return v > 0.5 ? 0x1A8F9A : 0x16BFA0;
        return v > 0.7 ? 0x14505C : 0x0E3A44;
    }

    public static void draw(MatrixStack ms, OrderedRenderCommandQueue queue, ModelPart body, int light) {
        if (!Cfg.katana) return;
        ensure();
        if (failed || root == null) return;
        long now = System.currentTimeMillis();
        if (painted != Cfg.katanaStyle || (Cfg.katanaStyle == 2 && now - last >= 110)) { last = now; try { repaint(); } catch (Throwable t) { failed = true; t.printStackTrace(); return; } }
        root.setOrigin(0f, 6.5f, 3.1f);          // on the back, a little off the body so armour does not hide it
        root.roll = (float) Math.toRadians(Cfg.katanaTilt);
        root.pitch = 0.1f;
        ms.push();
        body.applyTransform(ms);
        queue.submitModelPart(root, ms, RenderLayers.entityCutout(ID), light, OverlayTexture.DEFAULT_UV, null);
        ms.pop();
    }
}
