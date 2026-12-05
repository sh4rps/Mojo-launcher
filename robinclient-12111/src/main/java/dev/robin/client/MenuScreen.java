package dev.robin.client;

import dev.robin.client.cos.CosmeticsScreen;
import dev.robin.client.blur.MotionBlurMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Main mod menu (Right Shift). Every module: ON/OFF button + a gear for its settings. */
public class MenuScreen extends Screen {
    private final Screen parent;
    private int page;
    private record Entry(String name, BooleanSupplier on, Runnable toggle, Runnable gear) { }
    private final List<Entry> entries = new ArrayList<>();

    public MenuScreen(Screen parent) {
        super(Text.literal("RobinUI v1"));
        this.parent = parent;
        MinecraftClient mc = MinecraftClient.getInstance();
        for (Mods.Mod m : Mods.ALL)
            entries.add(new Entry(m.name, m::on, () -> m.setOn(!m.on()), m.opts.isEmpty() ? null : () -> mc.setScreen(new ModScreen(this, m))));
        entries.add(new Entry("Motion blur HUD", MotionBlurMod::isEnabled, () -> MotionBlurMod.setEnabled(!MotionBlurMod.isEnabled()), () -> mc.setScreen(new MotionScreen(this))));
        entries.add(new Entry("Robin Cosmetics", null, null, () -> mc.setScreen(new CosmeticsScreen(this))));
    }

    @Override protected void init() {
        int cw = Math.min(190, (width - 30) / 2);
        int lx = width / 2 - cw - 5, rx = width / 2 + 5;
        int rows = Math.max(2, (height - 84) / 22), per = rows * 2;
        int pages = (entries.size() + per - 1) / per;
        page = Math.max(0, Math.min(page, pages - 1));
        for (int i = page * per; i < Math.min(entries.size(), (page + 1) * per); i++) {
            Entry e = entries.get(i);
            int idx = i - page * per, col = idx / rows, row = idx % rows;
            int x = col == 0 ? lx : rx, y = 34 + row * 22;
            if (e.on == null) {
                addDrawableChild(ButtonWidget.builder(Text.literal(e.name + "  >"), b -> e.gear.run()).dimensions(x, y, cw, 20).build());
                continue;
            }
            boolean on = e.on.getAsBoolean();
            int mw = e.gear == null ? cw : cw - 22;
            addDrawableChild(ButtonWidget.builder(Text.literal(e.name + ": ").append(Text.literal(on ? "ON" : "OFF").styled(s -> s.withColor(on ? 0x55FF55 : 0xFF5555))),
                    b -> { e.toggle.run(); clearAndInit(); }).dimensions(x, y, mw, 20).build());
            if (e.gear != null) addDrawableChild(ButtonWidget.builder(Text.literal("⚙"), b -> e.gear.run()).dimensions(x + cw - 20, y, 20, 20).build());
        }
        int bw = Math.min(width - 20, 440) / 5 - 4, bx = width / 2 - (bw + 4) * 5 / 2 + 2, by = height - 26;
        addDrawableChild(ButtonWidget.builder(Text.literal("<"), b -> { page--; clearAndInit(); }).dimensions(bx, by, bw, 20).build()).active = page > 0;
        addDrawableChild(ButtonWidget.builder(Text.literal("Edit HUD"), b -> client.setScreen(new HudEditScreen(this))).dimensions(bx + (bw + 4), by, bw, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Skin"), b -> client.setScreen(new SkinScreen(this))).dimensions(bx + (bw + 4) * 2, by, bw, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close()).dimensions(bx + (bw + 4) * 3, by, bw, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal(">"), b -> { page++; clearAndInit(); }).dimensions(bx + (bw + 4) * 4, by, bw, 20).build()).active = page < pages - 1;
    }

    @Override public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("RobinUI v1").styled(s -> s.withColor(0x55FFFF)), width / 2, 12, 0xFFFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("ON/OFF button = module, gear = its settings"), width / 2, 22, 0xFFAAAAAA);
    }

    @Override public boolean shouldPause() { return false; }
    @Override public void removed() { Cfg.save(); }
    @Override public void close() { client.setScreen(parent); }
}
