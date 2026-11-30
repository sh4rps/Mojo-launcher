package dev.robin.cosmetics;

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
            paint();
            tex.upload();
        } catch (Throwable t) { failed = true; t.printStackTrace(); }
    }

    private static void rect(NativeImage img, int x0, int y0, int w, int h, java.util.function.BiFunction<Integer, Integer, Integer> f) {
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) img.setColorArgb(x0 + x, y0 + y, 0xFF000000 | f.apply(x, y));
    }

    private static void paint() {
        NativeImage img = tex.getImage();
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) img.setColorArgb(x, y, 0);
        rect(img, 0, 0, 8, 9, (x, y) -> y % 2 == 0 ? RED : DARK);                                   // wrapped handle
        rect(img, 10, 0, 12, 4, (x, y) -> (x + y) % 3 == 0 ? GOLD2 : GOLD);                          // pommel
        rect(img, 24, 0, 14, 4, (x, y) -> (x + y) % 4 == 0 ? GOLD2 : GOLD);                          // guard
        rect(img, 0, 12, 6, 16, (x, y) -> (x == 2 || x == 5) && y > 1 ? LIGHT : y % 5 == 4 ? DARK : RED);   // blade
        rect(img, 8, 12, 6, 8, (x, y) -> {                                                            // black jagged tip with red streaks
            int k = (x * 3 + y * 5) % 7;
            return k < 3 ? BLACK : (x + y) % 4 == 0 ? GREY : k == 3 ? DARK : RED;
        });
    }

    public static void draw(MatrixStack ms, OrderedRenderCommandQueue queue, ModelPart body, int light) {
        if (!Cfg.katana) return;
        ensure();
        if (failed || root == null) return;
        root.setOrigin(0f, 6.5f, 3.1f);          // on the back, a little off the body so armour does not hide it
        root.roll = (float) Math.toRadians(Cfg.katanaTilt);
        root.pitch = 0.1f;
        ms.push();
        body.applyTransform(ms);
        queue.submitModelPart(root, ms, RenderLayers.entityCutout(ID), light, OverlayTexture.DEFAULT_UV, null);
        ms.pop();
    }
}
