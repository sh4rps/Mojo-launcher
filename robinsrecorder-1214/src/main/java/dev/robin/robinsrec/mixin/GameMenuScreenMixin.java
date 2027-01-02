package dev.robin.robinsrec.mixin;

import dev.robin.robinsrec.RecorderManager;
import dev.robin.robinsrec.RecorderScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds the "Robin's Recorder" button to the Minecraft pause menu. */
@Mixin(GameMenuScreen.class)
public abstract class GameMenuScreenMixin {
    @Inject(method = "initWidgets", at = @At("TAIL"))
    private void robinsrec$addRecorderButton(CallbackInfo ci) {
        try {
            Screen self = (Screen) (Object) this;
            int scaledW = MinecraftClient.getInstance().getWindow().getScaledWidth();
            int bw = Math.min(150, Math.max(80, scaledW - 8));
            String label = RecorderManager.isActive() ? "\u25CF Robin's Recorder (REC)" : "Robin's Recorder";
            ButtonWidget button = ButtonWidget.builder(Text.literal(label),
                            b -> MinecraftClient.getInstance().setScreen(new RecorderScreen(self)))
                    .dimensions(4, 4, bw, 20).build();
            ((ScreenInvoker) self).robinsrec$addDrawableChild(button);
        } catch (Throwable ignored) {
            // menu must still work if the button cannot be added
        }
    }
}
