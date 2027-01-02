package dev.robin.robinsrec;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** In-game settings and controls for Robin's Recorder. */
public class RecorderScreen extends Screen {
    private final Screen parent;
    private ButtonWidget startBtn;
    private ButtonWidget pauseBtn;
    private ButtonWidget fpsBtn;
    private ButtonWidget resBtn;
    private ButtonWidget bitrateBtn;

    public RecorderScreen(Screen parent) {
        super(Text.literal("Robin's Recorder"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int gap = 8;
        int colW = Math.min(170, Math.max(90, (width - 40) / 2));
        int totalW = colW * 2 + gap;
        int left = (width - totalW) / 2;
        int right = left + colW + gap;
        int y = height / 2 - 24;

        startBtn = addDrawableChild(ButtonWidget.builder(Text.literal("Start Recording"), b -> onStart())
                .dimensions(left, y, colW, 20).build());
        pauseBtn = addDrawableChild(ButtonWidget.builder(Text.literal("Pause Recording"), b -> onPause())
                .dimensions(right, y, colW, 20).build());
        y += 24;
        fpsBtn = addDrawableChild(ButtonWidget.builder(Text.literal("FPS: 60"), b -> {
            RecorderConfig.get().nextFps();
            refresh();
        }).dimensions(left, y, colW, 20).build());
        resBtn = addDrawableChild(ButtonWidget.builder(Text.literal("Resolution: 720p"), b -> {
            RecorderConfig.get().nextResolution();
            refresh();
        }).dimensions(right, y, colW, 20).build());
        y += 24;
        bitrateBtn = addDrawableChild(ButtonWidget.builder(Text.literal("Bitrate: 12 Mbps"), b -> {
            RecorderConfig.get().nextBitrate();
            refresh();
        }).dimensions(left, y, colW, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close())
                .dimensions(right, y, colW, 20).build());
        refresh();
    }

    private void onStart() {
        if (RecorderManager.isActive()) {
            RecorderManager.stop();
            refresh();
            return;
        }
        boolean ok = RecorderManager.start(client);
        if (ok) {
            client.setScreen(null);
            return;
        }
        refresh();
    }

    private void onPause() {
        RecorderManager.State st = RecorderManager.state();
        if (st == RecorderManager.State.PAUSED) RecorderManager.resume();
        else if (st == RecorderManager.State.RECORDING) RecorderManager.pause();
        refresh();
    }

    private void refresh() {
        RecorderConfig cfg = RecorderConfig.get();
        RecorderManager.State st = RecorderManager.state();
        boolean active = RecorderManager.isActive();
        if (startBtn != null) startBtn.setMessage(Text.literal(active ? "Stop Recording" : "Start Recording"));
        if (pauseBtn != null) {
            pauseBtn.setMessage(Text.literal(st == RecorderManager.State.PAUSED ? "Resume Recording" : "Pause Recording"));
            pauseBtn.active = st == RecorderManager.State.RECORDING || st == RecorderManager.State.PAUSED;
        }
        if (fpsBtn != null) {
            fpsBtn.setMessage(Text.literal("FPS: " + cfg.fps));
            fpsBtn.active = !active;
        }
        if (resBtn != null) {
            resBtn.setMessage(Text.literal("Resolution: " + cfg.shortSide + "p"));
            resBtn.active = !active;
        }
        if (bitrateBtn != null) {
            bitrateBtn.setMessage(Text.literal("Bitrate: " + cfg.bitrateMbps + " Mbps"));
            bitrateBtn.active = !active;
        }
    }

    @Override
    public void tick() {
        refresh();
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int cx = width / 2;
        ctx.drawCenteredTextWithShadow(textRenderer, this.title, cx, 12, 0xFFFFA040);

        RecorderManager.State st = RecorderManager.state();
        String status;
        int color;
        switch (st) {
            case STARTING:
                status = "Starting...";
                color = 0xFFFF55;
                break;
            case RECORDING:
                status = "Recording  " + RecorderManager.formatTime();
                color = 0x55FF55;
                break;
            case PAUSED:
                status = "Paused  " + RecorderManager.formatTime();
                color = 0xFFFF55;
                break;
            case STOPPING:
                status = "Saving...";
                color = 0xFFFF55;
                break;
            default:
                status = "Idle";
                color = 0xAAAAAA;
        }
        int y = 26;
        ctx.drawCenteredTextWithShadow(textRenderer, "Status: " + status, cx, y, color);
        y += 11;
        String err = RecorderManager.lastError();
        if (st == RecorderManager.State.IDLE && err != null && !err.isEmpty()) {
            for (String line : wrap("Error: " + err, 70, 2)) {
                ctx.drawCenteredTextWithShadow(textRenderer, line, cx, y, 0xFF5555);
                y += 11;
            }
        }
        String saved = RecorderManager.lastSavedName();
        if (saved != null && !saved.isEmpty()) {
            ctx.drawCenteredTextWithShadow(textRenderer, "Last saved: " + saved + " (" + RecorderManager.lastSavedSizeText() + ")", cx, y, 0xAAAAAA);
        }

        ctx.drawCenteredTextWithShadow(textRenderer, "Output folder: robins-recorder/", cx, height - 40, 0xAAAAAA);
        ctx.drawCenteredTextWithShadow(textRenderer, "No FFmpeg needed. Video only (no audio). 120 FPS records as fast as the game runs.", cx, height - 28, 0x808080);
        ctx.drawCenteredTextWithShadow(textRenderer, "Tap Done to go back. Changes apply to the next recording.", cx, height - 16, 0x808080);
    }

    private static java.util.List<String> wrap(String s, int width, int maxLines) {
        java.util.List<String> out = new java.util.ArrayList<>();
        String rest = s;
        while (!rest.isEmpty() && out.size() < maxLines) {
            if (rest.length() <= width) {
                out.add(rest);
                rest = "";
            } else if (out.size() == maxLines - 1) {
                out.add(rest.substring(0, width - 3) + "...");
                rest = "";
            } else {
                int cut = rest.lastIndexOf(' ', width);
                if (cut < width / 2) cut = width;
                out.add(rest.substring(0, cut));
                rest = rest.substring(cut).trim();
            }
        }
        return out;
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
