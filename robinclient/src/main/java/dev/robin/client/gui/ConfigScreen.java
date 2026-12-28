package dev.robin.client.gui;

import dev.robin.client.config.RobinConfig;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;

import java.nio.file.Path;
import java.util.List;

public class ConfigScreen extends RobinScreen {
    private TextFieldWidget nameField;

    public ConfigScreen(Screen parent) { super("Configurations", parent); }

    @Override
    protected void init() {
        nameField = new TextFieldWidget(textRenderer, width / 2 - 90, height / 2 - 150, 180, 16, net.minecraft.text.Text.literal("New config name"));
        nameField.setText("profile");
        addDrawableChild(nameField);
    }

    @Override
    protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float delta) {
        int cx = width / 2 - 160, cy = height / 2 - 170, cw = 320, ch = 340;
        panel(ctx, cx, cy, cw, ch);
        ctx.drawText(textRenderer, "Configurations", cx + 14, cy + 10, 0xFFFFFFFF, true);
        ctx.drawText(textRenderer, "Active: " + RobinConfig.INSTANCE.getActiveProfile(), cx + 14, cy + 24, 0xFF8880A0, false);

        nameField.setX(cx + 14); nameField.setY(cy + 40);
        nameField.render(ctx, mouseX, mouseY, delta);
        button(ctx, cx + 14, cy + 60, cw - 28, 18, "Create / Save As", false, () -> {
            String n = nameField.getText().isBlank() ? "profile" : nameField.getText();
            RobinConfig.INSTANCE.createProfile(n);
        });

        List<String> profiles = RobinConfig.INSTANCE.listProfiles();
        int ly = cy + 86;
        for (String p : profiles) {
            if (ly > cy + ch - 34) break;
            card(ctx, cx + 14, ly, cw - 28, 24, p.equals(RobinConfig.INSTANCE.getActiveProfile()));
            ctx.drawText(textRenderer, p, cx + 22, ly + 8, 0xFFFFFFFF, false);
            button(ctx, cx + cw - 150, ly + 3, 46, 18, "Load", false, () -> RobinConfig.INSTANCE.load(p));
            button(ctx, cx + cw - 100, ly + 3, 46, 18, "Export", false, () -> {
                Path out = RobinConfig.INSTANCE.exportProfile(p);
                if (client.player != null) client.player.sendMessage(net.minecraft.text.Text.literal("Exported to " + out), false);
            });
            button(ctx, cx + cw - 50, ly + 3, 36, 18, "Del", false, () -> RobinConfig.INSTANCE.deleteProfile(p));
            ly += 28;
        }

        button(ctx, cx + 14, cy + ch - 50, cw - 28, 18, "Reset Entire Client", false, () -> {
            for (var m : dev.robin.client.module.ModuleManager.INSTANCE.getAll()) {
                for (var s : m.getSettings()) resetSetting(s);
            }
        });
        button(ctx, cx + cw / 2 - 40, cy + ch - 24, 80, 18, "Back", false, () -> client.setScreen(parent));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void resetSetting(dev.robin.client.module.Setting s) {
        s.setValue(s.getDefaultValue());
    }
}
