package dev.robin.client.mixin;

import dev.robin.client.Cfg;
import dev.robin.client.Mods;
import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(WorldRenderer.class)
public class OutlineMixin {
    @ModifyVariable(method = "drawBlockOutline", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private int robinui$color(int color) {
        if (!Mods.on("blockhl")) return color;
        int rgb = Cfg.b("blockhl.rainbow", false) ? java.awt.Color.HSBtoRGB((System.currentTimeMillis() % 3000) / 3000f, 0.9f, 1f) & 0xFFFFFF : Cfg.color("blockhl.color", 0x00FFFF);
        int a = Math.max(10, Math.min(100, Cfg.i("blockhl.alpha", 100))) * 255 / 100;
        return (a << 24) | rgb;
    }

    @ModifyVariable(method = "drawBlockOutline", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private float robinui$width(float width) {
        return Mods.on("blockhl") ? Cfg.i("blockhl.width", 3) : width;
    }
}
