package dev.robin.client.hud;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import dev.robin.client.module.Setting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

import java.util.List;

/**
 * Base for every HUD module. Adds the shared position/style settings the HUD editor shows
 * (x/y as a fraction of the screen so it survives resolution changes, scale, colors, background,
 * border, shadow) and a generic multi-line text renderer; most HUD modules only implement
 * {@link #getLines(MinecraftClient)}. Modules with a non-text layout (Keystrokes) override
 * {@link #render}.
 */
public abstract class HudModule extends Module {
    public final Setting<Float> x = add(Setting.floatRange("X", "Horizontal position (fraction of screen width)", 0.02f, 0f, 1f, 0.002f));
    public final Setting<Float> y = add(Setting.floatRange("Y", "Vertical position (fraction of screen height)", 0.02f, 0f, 1f, 0.002f));
    public final Setting<Float> scale = add(Setting.floatRange("Scale", "Text/element scale", 1.0f, 0.5f, 3.0f, 0.05f));
    public final Setting<Integer> textColor = add(Setting.color("Text Color", "Text color", 0xFFFFFFFF));
    public final Setting<Boolean> background = add(Setting.bool("Background", "Draw a background panel", true));
    public final Setting<Integer> bgColor = add(Setting.color("Background Color", "Background color (ARGB)", 0x90101018));
    public final Setting<Boolean> shadow = add(Setting.bool("Text Shadow", "Draw a text drop-shadow", true));
    public final Setting<Boolean> border = add(Setting.bool("Border", "Draw a 1px border around the panel", false));
    public final Setting<Integer> borderColor = add(Setting.color("Border Color", "Border color", 0xFFFFFFFF));
    public final Setting<Boolean> roundedCorners = add(Setting.bool("Rounded Corners", "Soften the panel corners", true));

    protected HudModule(String name, String description) {
        super(name, description, Category.HUD);
    }

    /** Lines of text to render, top to bottom. Empty/null hides the panel this frame. */
    public List<String> getLines(MinecraftClient client) { return List.of(); }

    public void render(DrawContext ctx, MinecraftClient client) {
        List<String> lines = getLines(client);
        if (lines == null || lines.isEmpty()) return;
        TextRenderer tr = client.textRenderer;
        float sc = scale.getValue();
        int px = Math.round(x.getValue() * ctx.getScaledWindowWidth());
        int py = Math.round(y.getValue() * ctx.getScaledWindowHeight());

        int maxWidth = 0;
        for (String l : lines) maxWidth = Math.max(maxWidth, tr.getWidth(l));
        int lineHeight = tr.fontHeight + 2;
        int totalHeight = lineHeight * lines.size() + 4;
        int totalWidth = maxWidth + 8;

        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(px, py);
        ctx.getMatrices().scale(sc, sc);

        if (background.getValue()) {
            if (roundedCorners.getValue()) {
                HudPaint.roundedRect(ctx, 0, 0, totalWidth, totalHeight, 4, bgColor.getValue());
            } else {
                ctx.fill(0, 0, totalWidth, totalHeight, bgColor.getValue());
            }
        }
        if (border.getValue()) {
            ctx.drawBorder(0, 0, totalWidth, totalHeight, borderColor.getValue());
        }

        int ty = 4;
        for (String l : lines) {
            if (shadow.getValue()) {
                ctx.drawText(tr, l, 4, ty, textColor.getValue(), true);
            } else {
                ctx.drawText(tr, l, 4, ty, textColor.getValue(), false);
            }
            ty += lineHeight;
        }
        ctx.getMatrices().popMatrix();
    }

    /** Rough pixel size at scale 1, used by the HUD editor for drag hit-testing. */
    public int[] measure(MinecraftClient client) {
        List<String> lines = getLines(client);
        if (lines == null || lines.isEmpty()) lines = List.of(getName());
        TextRenderer tr = client.textRenderer;
        int maxWidth = 0;
        for (String l : lines) maxWidth = Math.max(maxWidth, tr.getWidth(l));
        int h = (tr.fontHeight + 2) * lines.size() + 4;
        return new int[]{(maxWidth + 8), h};
    }
}
