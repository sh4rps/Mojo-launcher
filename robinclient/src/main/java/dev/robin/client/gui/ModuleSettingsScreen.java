package dev.robin.client.gui;

import dev.robin.client.module.Module;
import dev.robin.client.module.Setting;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;

import java.util.HashMap;
import java.util.Map;

/**
 * One generic settings editor reused for every module - including the Crosshair ("Crosshair
 * Editor") and Theme ("Theme Editor") modules, so there is a single, consistent place every slider/
 * color/toggle/text setting lives and saves from.
 */
public class ModuleSettingsScreen extends RobinScreen {
    private final Module module;
    private final Map<Setting<?>, TextFieldWidget> textFields = new HashMap<>();
    private Setting<?> draggingSlider = null;

    public ModuleSettingsScreen(Module module, Screen parent) {
        super(module.getName(), parent);
        this.module = module;
    }

    @Override
    protected void init() {
        for (Setting<?> s : module.getSettings()) {
            if (s.getType() == dev.robin.client.module.SettingType.STRING) {
                TextFieldWidget tf = new TextFieldWidget(textRenderer, 0, 0, 180, 16, net.minecraft.text.Text.literal(s.getName()));
                tf.setText(s.asString());
                tf.setChangedListener(v -> { @SuppressWarnings("unchecked") Setting<String> ss = (Setting<String>) s; ss.setValue(v); dev.robin.client.config.RobinConfig.INSTANCE.autosave(); });
                addDrawableChild(tf);
                textFields.put(s, tf);
            }
        }
    }

    @Override
    protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float delta) {
        int cx = width / 2 - 180, cy = height / 2 - 200, cw = 360, ch = 400;
        panel(ctx, cx, cy, cw, ch);
        ctx.drawText(textRenderer, module.getName(), cx + 14, cy + 10, 0xFFFFFFFF, true);
        button(ctx, cx + cw - 64, cy + 8, 50, 16, module.isEnabled() ? "ON" : "OFF", module.isEnabled(), module::toggle);

        int sy = cy + 32;
        int rowH = 30;
        for (Setting<?> s : module.getSettings()) {
            if (sy > cy + ch - 34) break; // keep it on one screen for now; long lists will scroll in a follow-up
            ctx.drawText(textRenderer, s.getName(), cx + 14, sy, 0xFFB0A8C0, false);
            drawControl(ctx, s, cx + 14, sy + 10, cw - 28, mouseX, mouseY);
            sy += rowH;
        }

        if (module instanceof dev.robin.client.module.pvp.CrosshairModule || module instanceof ThemeModule) {
            // small live preview, since there's no separate preview widget in this generic screen
            ctx.drawText(textRenderer, "(live preview: open behind this panel)", cx + 14, cy + ch - 30, 0xFF8880A0, false);
        }

        button(ctx, cx + cw / 2 - 40, cy + ch - 24, 80, 18, "Back", false, () -> client.setScreen(parent));
    }

    @SuppressWarnings("unchecked")
    private void drawControl(DrawContext ctx, Setting<?> s, int x, int y, int w, int mouseX, int mouseY) {
        switch (s.getType()) {
            case BOOLEAN -> {
                Setting<Boolean> b = (Setting<Boolean>) s;
                button(ctx, x, y, 70, 16, b.getValue() ? "ON" : "OFF", b.getValue(), () -> { b.setValue(!b.getValue()); dev.robin.client.config.RobinConfig.INSTANCE.autosave(); });
            }
            case FLOAT, INT -> {
                double frac = (s.asFloat() - s.getMin()) / Math.max(0.0001, (s.getMax() - s.getMin()));
                card(ctx, x, y, w, 14, false);
                int fillW = (int) (w * Math.max(0, Math.min(1, frac)));
                ctx.fill(x, y, x + fillW, y + 14, theme().accent());
                String txt = s.getType() == dev.robin.client.module.SettingType.INT ? String.valueOf(s.asInt()) : String.format("%.2f", s.asFloat());
                ctx.drawText(textRenderer, txt, x + w - textRenderer.getWidth(txt) - 4, y + 3, 0xFFFFFFFF, true);
                regions.add(new ClickRegion(x, y, w, 14, () -> applySliderDrag(s, x, w, mouseX)));
            }
            case COLOR -> {
                Setting<Integer> c = (Setting<Integer>) s;
                ctx.fill(x, y, x + 24, y + 14, c.getValue());
                ctx.drawBorder(x, y, 24, 14, 0xFFFFFFFF);
                String hex = String.format("#%08X", c.getValue());
                ctx.drawText(textRenderer, hex, x + 30, y + 3, 0xFFFFFFFF, true);
                regions.add(new ClickRegion(x, y, 24, 14, () -> {
                    // left click cycles a small palette; good enough without a full color-wheel widget
                    int[] palette = {0xFFFFFFFF, 0xFF8B5CF6, 0xFF3A8DFF, 0xFFE23D3D, 0xFF3DCB6C, 0xFFFFD700, 0xFF000000};
                    int idx = 0;
                    for (int i = 0; i < palette.length; i++) if (palette[i] == (c.getValue() | 0xFF000000)) idx = i;
                    c.setValue(palette[(idx + 1) % palette.length]);
                    dev.robin.client.config.RobinConfig.INSTANCE.autosave();
                }));
            }
            case ENUM -> {
                Setting<String> e = (Setting<String>) s;
                button(ctx, x, y, w, 16, e.getValue(), false, () -> {
                    var opts = e.getOptions();
                    int idx = opts.indexOf(e.getValue());
                    String next = opts.get((idx + 1) % opts.size());
                    e.setValue(next);
                    if (module instanceof ThemeModule tm && s.getName().equals("Preset Theme")) tm.applyPreset(next);
                    dev.robin.client.config.RobinConfig.INSTANCE.autosave();
                });
            }
            case STRING -> {
                TextFieldWidget tf = textFields.get(s);
                if (tf != null) { tf.setX(x); tf.setY(y); tf.setWidth(w); tf.render(ctx, mouseX, mouseY, 0); }
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void applySliderDrag(Setting<?> s, int x, int w, int mouseX) {
        double frac = Math.max(0, Math.min(1, (mouseX - x) / (double) w));
        double value = s.getMin() + frac * (s.getMax() - s.getMin());
        if (s.getType() == dev.robin.client.module.SettingType.INT) {
            ((Setting<Integer>) s).setValue((int) Math.round(value));
        } else {
            double step = s.getStep();
            double snapped = Math.round(value / step) * step;
            ((Setting<Float>) s).setValue((float) snapped);
        }
        dev.robin.client.config.RobinConfig.INSTANCE.autosave();
    }
}
