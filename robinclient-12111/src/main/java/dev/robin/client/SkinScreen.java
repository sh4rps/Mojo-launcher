package dev.robin.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.PlayerSkinWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.text.Text;
import net.minecraft.client.util.DefaultSkinHelper;

import java.util.function.Supplier;

/** Change your skin. The 3D player on the left turns 360 degrees when you drag it. */
public class SkinScreen extends Screen {
    private final Screen parent;
    private TextFieldWidget nameBox, pathBox;
    private static String lastName = "", lastPath = "";

    public SkinScreen(Screen parent) { super(Text.literal("Skin")); this.parent = parent; }

    public static Supplier<SkinTextures> supplier() {
        MinecraftClient mc = MinecraftClient.getInstance();
        Supplier<SkinTextures> base;
        try { base = mc.getSkinProvider().supplySkinTextures(mc.getGameProfile(), false); }
        catch (Throwable t) { base = DefaultSkinHelper::getSteve; }
        final Supplier<SkinTextures> b = base;
        return () -> { SkinTextures s = b.get(); return SkinManager.active() ? SkinManager.apply(s) : s; };
    }

    /** The turning 3D player, also used on the title screen. */
    public static PlayerSkinWidget playerWidget(int w, int h) {
        return new PlayerSkinWidget(w, h, MinecraftClient.getInstance().getLoadedEntityModels(), supplier());
    }

    @Override protected void init() {
        int ph = Math.max(90, Math.min(190, height - 60)), pw = ph * 2 / 3;
        PlayerSkinWidget pl = playerWidget(pw, ph);
        pl.setPosition(14, height / 2 - ph / 2 + 6);
        addDrawableChild(pl);
        int x = 14 + pw + 16, w = Math.min(230, width - x - 10);
        if (w < 120) { x = 6; w = width - 12; }
        int y = 34;
        nameBox = new TextFieldWidget(textRenderer, x, y, w, 20, Text.literal("Minecraft name"));
        nameBox.setMaxLength(32); nameBox.setPlaceholder(Text.literal("Minecraft name (any account)")); nameBox.setText(lastName);
        addDrawableChild(nameBox);
        addDrawableChild(ButtonWidget.builder(Text.literal("Use this player's skin"), b -> { lastName = nameBox.getText(); SkinManager.fromName(lastName); }).dimensions(x, y + 22, w, 20).build());
        y += 50;
        pathBox = new TextFieldWidget(textRenderer, x, y, w, 20, Text.literal("PNG path"));
        pathBox.setMaxLength(300); pathBox.setPlaceholder(Text.literal("Path of a 64x64 skin .png")); pathBox.setText(lastPath);
        addDrawableChild(pathBox);
        addDrawableChild(ButtonWidget.builder(Text.literal("Load PNG file"), b -> { lastPath = pathBox.getText(); SkinManager.fromFile(lastPath); }).dimensions(x, y + 22, w, 20).build());
        y += 50;
        addDrawableChild(ButtonWidget.builder(Text.literal("Arms: " + (Cfg.b("skin.slim", false) ? "Slim (Alex)" : "Wide (Steve)")), b -> { Cfg.toggle("skin.slim", false); clearAndInit(); }).dimensions(x, y, w / 2 - 2, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Custom skin: " + (Cfg.b("skin.on", true) ? "ON" : "OFF")), b -> { Cfg.toggle("skin.on", true); clearAndInit(); }).dimensions(x + w / 2 + 2, y, w / 2 - 2, 20).build());
        y += 22;
        addDrawableChild(ButtonWidget.builder(Text.literal("Reset to normal skin"), b -> SkinManager.reset()).dimensions(x, y, w, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close()).dimensions(width / 2 - 50, height - 26, 100, 20).build());
    }

    @Override public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Skin changer"), width / 2, 12, 0xFF55FFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(SkinManager.status), width / 2, height - 40, 0xFFFFFF55);
    }

    @Override public boolean shouldPause() { return false; }
    @Override public void removed() { Cfg.save(); }
    @Override public void close() { client.setScreen(parent); }
}
