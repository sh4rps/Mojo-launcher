package dev.robin.fbtouch;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Recording and playback controls built from plain vanilla buttons. */
public class PanelScreen extends Screen {
    private final Screen parent;
    private String message = "";

    public PanelScreen(Screen parent) {
        super(Component.literal("Flashback"));
        this.parent = parent;
    }

    private interface Act { void run() throws Exception; }

    private void run(Act a) {
        try { a.run(); message = ""; }
        catch (Throwable t) {
            Throwable c = t.getCause() != null ? t.getCause() : t;
            message = "Failed: " + c.getClass().getSimpleName() + (c.getMessage() == null ? "" : " - " + c.getMessage());
        }
        rebuild();
    }

    private void rebuild() { this.clearWidgets(); this.init(); }

    @Override
    protected void init() {
        int cx = this.width / 2, w = Math.min(220, this.width - 20), x = cx - w / 2, y = 34, step = 24;
        if (Fb.isInReplay()) {
            boolean paused = Fb.replayPaused();
            addRenderableWidget(Button.builder(Component.literal(paused ? "Play" : "Pause"), b -> run(() -> Fb.setReplayPaused(!Fb.replayPaused()))).bounds(x, y, w, 20).build());
            y += step;
            int q = (w - 6) / 4;
            int[] secs = {-60, -10, 10, 60};
            String[] names = {"-1m", "-10s", "+10s", "+1m"};
            for (int i = 0; i < 4; i++) {
                final int s = secs[i];
                addRenderableWidget(Button.builder(Component.literal(names[i]), b -> run(() -> Fb.seekTo(Fb.tick() + s * 20))).bounds(x + i * (q + 2), y, q, 20).build());
            }
            y += step;
            addRenderableWidget(Button.builder(Component.literal("Restart"), b -> run(() -> Fb.seekTo(0))).bounds(x, y, w, 20).build());
            y += step;
        } else {
            if (!Fb.isRecording()) {
                addRenderableWidget(Button.builder(Component.literal("Start recording"), b -> run(Fb::startRecording)).bounds(x, y, w, 20).build());
                y += step;
            } else {
                boolean p = Fb.isRecordingPaused();
                addRenderableWidget(Button.builder(Component.literal(p ? "Resume recording" : "Pause recording"), b -> run(() -> Fb.pauseRecording(!Fb.isRecordingPaused()))).bounds(x, y, w, 20).build());
                y += step;
                addRenderableWidget(Button.builder(Component.literal("Save and finish"), b -> run(Fb::finishRecording)).bounds(x, y, w, 20).build());
                y += step;
                addRenderableWidget(Button.builder(Component.literal("Cancel recording"), b -> run(Fb::cancelRecording)).bounds(x, y, w, 20).build());
                y += step;
            }
        }
        addRenderableWidget(Button.builder(Component.literal("Open replay..."), b -> Minecraft.getInstance().setScreen(new ReplayListScreen(this))).bounds(x, y, w, 20).build());
        y += step;
        addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose()).bounds(x, y + 6, w, 20).build());
    }

    @Override
    public void onClose() { Minecraft.getInstance().setScreen(parent); }

    @Override
    public void render(GuiGraphics g, int mx, int my, float dt) {
        super.render(g, mx, my, dt);
        g.drawCenteredString(this.font, this.title, this.width / 2, 12, 0xFFFFFFFF);
        String status;
        if (Fb.isInReplay()) {
            int t = Fb.tick(), tot = Fb.totalTicks();
            status = fmt(t) + " / " + fmt(tot) + (Fb.replayPaused() ? "  (paused)" : "");
        } else if (Fb.isRecording()) status = Fb.isRecordingPaused() ? "Recording paused" : "Recording...";
        else status = "Not recording";
        g.drawCenteredString(this.font, status, this.width / 2, 22, 0xFFAAAAAA);
        if (!message.isEmpty()) g.drawCenteredString(this.font, message, this.width / 2, this.height - 16, 0xFFFF5555);
    }

    private static String fmt(int ticks) {
        int s = ticks / 20;
        return (s / 60) + ":" + String.format("%02d", s % 60);
    }
}
