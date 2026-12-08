package dev.rix.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

/** Create, rename-by-adding, colour, enable/disable and delete waypoints. */
public class WaypointScreen extends Screen {
    private final Screen parent; private TextFieldWidget name; private int page, newColor;

    public WaypointScreen(Screen parent) { super(Text.literal("Waypoints")); this.parent = parent; }

    @Override protected void init() {
        Waypoints.sync(client);
        int w = Math.min(width - 20, 360), x = width / 2 - w / 2;
        name = new TextFieldWidget(textRenderer, x, 28, w - 190, 20, Text.literal("Name"));
        name.setPlaceholder(Text.literal("Waypoint name"));
        name.setMaxLength(24);
        addDrawableChild(name);
        addDrawableChild(ButtonWidget.builder(Text.literal("Colour").styled(s -> s.withColor(Waypoints.COLORS[newColor])), b -> { newColor = (newColor + 1) % Waypoints.COLORS.length; clearAndInit(); })
                .dimensions(x + w - 186, 28, 56, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Add here"), b -> {
            String n = name.getText().trim();
            Waypoints.add(client, n.isEmpty() ? "WP " + (Waypoints.LIST.size() + 1) : n, Waypoints.COLORS[newColor]);
            clearAndInit();
        }).dimensions(x + w - 126, 28, 126, 20).build());
        int rows = Math.max(2, (height - 100) / 22);
        int pages = Math.max(1, (Waypoints.LIST.size() + rows - 1) / rows);
        page = Math.max(0, Math.min(page, pages - 1));
        for (int i = page * rows; i < Math.min(Waypoints.LIST.size(), (page + 1) * rows); i++) {
            final Waypoints.WP wp = Waypoints.LIST.get(i);
            int y = 56 + (i - page * rows) * 22;
            addDrawableChild(ButtonWidget.builder(Text.literal(wp.name + "  " + wp.x + " " + wp.y + " " + wp.z).styled(s -> s.withColor(wp.color)), b -> { }).dimensions(x, y, w - 150, 20).build()).active = false;
            addDrawableChild(ButtonWidget.builder(Text.literal(wp.on ? "ON" : "OFF"), b -> { wp.on = !wp.on; Waypoints.save(client); clearAndInit(); }).dimensions(x + w - 146, y, 40, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Col"), b -> { int c = 0; for (int k = 0; k < Waypoints.COLORS.length; k++) if (Waypoints.COLORS[k] == wp.color) c = k; wp.color = Waypoints.COLORS[(c + 1) % Waypoints.COLORS.length]; Waypoints.save(client); clearAndInit(); })
                    .dimensions(x + w - 102, y, 48, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Del"), b -> { Waypoints.LIST.remove(wp); Waypoints.save(client); clearAndInit(); }).dimensions(x + w - 50, y, 50, 20).build());
        }
        int by = height - 26;
        addDrawableChild(ButtonWidget.builder(Text.literal("<"), b -> { page--; clearAndInit(); }).dimensions(width / 2 - 130, by, 40, 20).build()).active = page > 0;
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close()).dimensions(width / 2 - 40, by, 80, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal(">"), b -> { page++; clearAndInit(); }).dimensions(width / 2 + 90, by, 40, 20).build()).active = page < pages - 1;
    }

    @Override public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 12, 0xFF55FFFF);
    }

    @Override public boolean shouldPause() { return false; }
    @Override public void removed() { Waypoints.save(client); }
    @Override public void close() { client.setScreen(parent); }
}
