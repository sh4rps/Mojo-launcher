package dev.robin.cosmetics.mixin;

import dev.robin.cosmetics.Capes;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.AssetInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayerEntity.class)
public class PlayerSkinMixin {
    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void rc$cape(CallbackInfoReturnable<SkinTextures> cir) {
        try {
            if (!dev.robin.cosmetics.Cfg.isSelf((net.minecraft.entity.Entity) (Object) this)) return;
            SkinTextures s = dev.robin.client.SkinManager.apply(cir.getReturnValue());
            cir.setReturnValue(s);
            if (dev.robin.cosmetics.Cfg.katana) {            // katana on the back: no cape (elytra keeps its own texture)
                cir.setReturnValue(new SkinTextures(s.body(), null, s.elytra(), s.model(), s.secure()));
                return;
            }
            AssetInfo.TextureAsset cape = Capes.asset();
            if (cape == null) return;
            cir.setReturnValue(new SkinTextures(s.body(), cape, cape, s.model(), s.secure()));
        } catch (Throwable ignored) { }
    }
}
