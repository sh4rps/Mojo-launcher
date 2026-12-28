package dev.robin.client.gui;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import dev.robin.client.module.ModuleManager;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.TextFieldWidget;

import java.util.List;

public class ClickGuiScreen extends RobinScreen {
    private Category selected = null; // null = All Modules
    private TextFieldWidget search;
    private int scroll = 0;

    public ClickGuiScreen() { super("Robin Client", null); }

    @Override
    protected void init() {
        search = new TextFieldWidget(textRenderer, width / 2 - 140, 30, 220, 16, net.minecraft.text.Text.literal("Search"));
        search.setPlaceholder(net.minecraft.text.Text.literal("Search modules..."));
        addDrawableChild(search);
    }

    @Override
    protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float delta) {
        int cx = width / 2 - 320, cy = height / 2 - 220, cw = 640, ch = 440;
        panel(ctx, cx, cy, cw, ch);

        // header
        ctx.drawText(textRenderer, "Robin Client", cx + 16, cy + 10, 0xFFFFFFFF, true);
        search.setX(cx + cw / 2 - 110); search.setY(cy + 8);
        search.render(ctx, mouseX, mouseY, delta);
        button(ctx, cx + cw - 190, cy + 8, 80, 18, "HUD Editor", false, () -> client.setScreen(new HudEditorScreen(this)));
        button(ctx, cx + cw - 104, cy + 8, 50, 18, "Theme", false, () -> client.setScreen(new ModuleSettingsScreen(theme(), this)));
        button(ctx, cx + cw - 48, cy + 8, 40, 18, "Configs", false, () -> client.setScreen(new ConfigScreen(this)));

        // sidebar
        int sx = cx + 10, sy = cy + 34, sw = 110;
        button(ctx, sx, sy, sw, 18, "All Modules", selected == null, () -> selected = null);
        sy += 22;
        for (Category c : new Category[]{Category.HUD, Category.PVP, Category.PERFORMANCE, Category.VISUAL, Category.UTILITY}) {
            button(ctx, sx, sy, sw, 18, c.display, selected == c, () -> selected = c);
            sy += 22;
        }

        // module list
        List<Module> mods;
        String q = search.getText();
        if (!q.isBlank()) mods = ModuleManager.INSTANCE.search(q);
        else if (selected == null) mods = ModuleManager.INSTANCE.getVisible();
        else mods = ModuleManager.INSTANCE.getByCategory(selected);

        int lx = cx + 132, ly = cy + 34, lw = cw - 142;
        int rowH = 34, rowGap = 4;
        int visibleRows = (ch - 44) / (rowH + rowGap);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, mods.size() - visibleRows)));
        for (int i = 0; i < visibleRows && i + scroll < mods.size(); i++) {
            Module m = mods.get(i + scroll);
            int ry = ly + i * (rowH + rowGap);
            card(ctx, lx, ry, lw, rowH, false);
            ctx.drawText(textRenderer, m.getName(), lx + 10, ry + 6, 0xFFFFFFFF, true);
            ctx.drawText(textRenderer, m.getDescription(), lx + 10, ry + 18, 0xFFB0A8C0, false);
            button(ctx, lx + lw - 150, ry + 8, 50, 18, m.isEnabled() ? "ON" : "OFF", m.isEnabled(), m::toggle);
            button(ctx, lx + lw - 94, ry + 8, 50, 18, "Settings", false, () -> client.setScreen(new ModuleSettingsScreen(m, this)));
            button(ctx, lx + lw - 38, ry + 8, 28, 18, "Bind", false, () -> client.setScreen(new KeybindScreen(m, this)));
        }
        if (mods.size() > visibleRows) {
            ctx.drawText(textRenderer, "(" + (scroll + 1) + "-" + Math.min(mods.size(), scroll + visibleRows) + " of " + mods.size() + ", scroll to see more)",
                    lx, cy + ch - 14, 0xFF8880A0, false);
        }
        button(ctx, cx + cw / 2 - 40, cy + ch - 24, 80, 18, "Close", false, this::close);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        scroll -= (int) Math.signum(verticalAmount);
        return true;
    }

    @Override
    public void close() { if (client != null) client.setScreen(null); }
}
