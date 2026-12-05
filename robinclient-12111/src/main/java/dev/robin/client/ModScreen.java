package dev.robin.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Settings of one module. */
public class ModScreen extends Screen {
    private final Screen parent; private final Mods.Mod mod; private int page;

    public ModScreen(Screen parent, Mods.Mod mod) { super(Text.literal(mod.name)); this.parent = parent; this.mod = mod; }

    @Override protected void init() {
        int cw = Math.min(190, (width - 30) / 2);
        int lx = width / 2 - cw - 5, rx = width / 2 + 5;
        addDrawableChild(ButtonWidget.builder(Text.literal(mod.name + ": " + (mod.on() ? "ON" : "OFF")), b -> { mod.setOn(!mod.on()); clearAndInit(); })
                .dimensions(width / 2 - cw / 2 - 5, 30, cw + 10, 20).build());
        int rows = Math.max(2, (height - 110) / 22), per = rows * 2;
        int pages = (mod.opts.size() + per - 1) / per;
        page = Math.max(0, Math.min(page, Math.max(0, pages - 1)));
        for (int i = page * per; i < Math.min(mod.opts.size(), (page + 1) * per); i++) {
            Opt o = mod.opts.get(i);
            int idx = i - page * per, col = idx / rows, row = idx % rows;
            int x = col == 0 ? lx : rx, y = 58 + row * 22;
            switch (o.kind) {
                case TOGGLE:
                    addDrawableChild(ButtonWidget.builder(Text.literal(o.label + ": " + (Cfg.b(o.key, o.def == 1) ? "ON" : "OFF")),
                            b -> { Cfg.toggle(o.key, o.def == 1); clearAndInit(); }).dimensions(x, y, cw, 20).build());
                    break;
                case CYCLE:
                    addDrawableChild(ButtonWidget.builder(Text.literal(o.label + ": " + o.names[Math.max(0, Math.min(o.max, Cfg.i(o.key, o.def)))]),
                            b -> { Cfg.set(o.key, (Cfg.i(o.key, o.def) + 1) % o.names.length); Cfg.save(); clearAndInit(); }).dimensions(x, y, cw, 20).build());
                    break;
                case SLIDER:
                    addDrawableChild(new Slide(x, y, cw, o.label, o.min, o.max, Cfg.i(o.key, o.def), o.suffix, v -> Cfg.set(o.key, v)));
                    break;
                case COLOR: {
                    int c = Cfg.color(o.key, o.def);
                    addDrawableChild(ButtonWidget.builder(Text.literal(o.label + ": ").append(Text.literal(String.format("#%06X", c)).styled(s -> s.withColor(c))),
                            b -> client.setScreen(new ColorScreen(this, o.key, o.label, o.def))).dimensions(x, y, cw, 20).build());
                    break;
                }
            }
        }
        int by = height - 26;
        addDrawableChild(ButtonWidget.builder(Text.literal("<"), b -> { page--; clearAndInit(); }).dimensions(width / 2 - 130, by, 40, 20).build()).active = page > 0;
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close()).dimensions(width / 2 - 40, by, 80, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal(">"), b -> { page++; clearAndInit(); }).dimensions(width / 2 + 90, by, 40, 20).build()).active = page < pages - 1;
    }

    @Override public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 14, 0xFF55FFFF);
        if (mod.opts.isEmpty()) ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("No extra settings - just ON/OFF"), width / 2, 70, 0xFFAAAAAA);
    }

    @Override public boolean shouldPause() { return false; }
    @Override public void removed() { Cfg.save(); }
    @Override public void close() { client.setScreen(parent); }
}
