package dev.robin.fbtouch;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/** Pick a replay from the Flashback replay folder with big paged buttons. */
public class ReplayListScreen extends Screen {
    private final Screen parent;
    private List<Path> replays = new ArrayList<>();
    private String error = "";
    private int page;

    public ReplayListScreen(Screen parent) {
        super(Component.literal("Replays"));
        this.parent = parent;
        try { replays = Fb.listReplays(); } catch (Throwable t) { error = "Cannot read replays: " + t; }
    }

    @Override
    protected void init() {
        int cx = this.width / 2, w = Math.min(260, this.width - 20), x = cx - w / 2;
        int perPage = Math.max(1, (this.height - 90) / 24);
        int pages = Math.max(1, (replays.size() + perPage - 1) / perPage);
        page = Math.max(0, Math.min(page, pages - 1));
        int y = 34;
        SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm");
        for (int i = page * perPage; i < Math.min(replays.size(), (page + 1) * perPage); i++) {
            Path p = replays.get(i);
            String name = p.getFileName().toString();
            if (name.endsWith(".zip")) name = name.substring(0, name.length() - 4);
            String label = df.format(new Date(p.toFile().lastModified())) + "  " + name;
            if (label.length() > 44) label = label.substring(0, 43) + "…";
            addRenderableWidget(Button.builder(Component.literal(label), b -> {
                try { Fb.openReplay(p); }
                catch (Throwable t) { error = "Open failed: " + (t.getCause() != null ? t.getCause() : t); rebuild(); }
            }).bounds(x, y, w, 20).build());
            y += 24;
        }
        int by = this.height - 28;
        addRenderableWidget(Button.builder(Component.literal("<"), b -> { page--; rebuild(); }).bounds(x, by, 40, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Back"), b -> onClose()).bounds(cx - 40, by, 80, 20).build());
        addRenderableWidget(Button.builder(Component.literal(">"), b -> { page++; rebuild(); }).bounds(x + w - 40, by, 40, 20).build());
    }

    private void rebuild() { this.clearWidgets(); this.init(); }

    @Override
    public void onClose() { Minecraft.getInstance().setScreen(parent); }

    @Override
    public void render(GuiGraphics g, int mx, int my, float dt) {
        super.render(g, mx, my, dt);
        g.drawCenteredString(this.font, this.title, this.width / 2, 12, 0xFFFFFFFF);
        if (replays.isEmpty() && error.isEmpty()) g.drawCenteredString(this.font, "No replays found", this.width / 2, 60, 0xFFAAAAAA);
        if (!error.isEmpty()) g.drawCenteredString(this.font, error, this.width / 2, this.height - 44, 0xFFFF5555);
    }
}
