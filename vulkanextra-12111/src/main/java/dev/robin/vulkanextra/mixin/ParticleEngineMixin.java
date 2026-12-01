package dev.robin.vulkanextra.mixin;

import dev.robin.vulkanextra.Cfg;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.IdentityHashMap;
import java.util.Map;

@Mixin(ParticleEngine.class)
public class ParticleEngineMixin {
    private static final Map<Object, String> GROUPS = new IdentityHashMap<>();

    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
    private void vulkanextra$filter(ParticleOptions opt, double x, double y, double z, double xa, double ya, double za,
                                    CallbackInfoReturnable<Particle> cir) {
        try {
            if (!Cfg.on("particles")) { cir.setReturnValue(null); return; }
            Object type = opt.getType();
            String g = GROUPS.get(type);
            if (g == null) {
                Identifier id = BuiltInRegistries.PARTICLE_TYPE.getKey(opt.getType());
                g = Cfg.particleGroup(id == null ? "" : id.getPath());
                GROUPS.put(type, g);
            }
            if (!Cfg.on(g)) cir.setReturnValue(null);
        } catch (Throwable ignored) { }
    }

    // Block break / block hit particles are added directly (they never go through createParticle).
    @Inject(method = "destroy", at = @At("HEAD"), cancellable = true, require = 0)
    private void vulkanextra$destroy(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state, CallbackInfo ci) {
        try { if (!Cfg.on("particles") || !Cfg.on("p_block")) ci.cancel(); } catch (Throwable ignored) { }
    }

    @Inject(method = "crack", at = @At("HEAD"), cancellable = true, require = 0)
    private void vulkanextra$crack(net.minecraft.core.BlockPos pos, net.minecraft.core.Direction dir, CallbackInfo ci) {
        try { if (!Cfg.on("particles") || !Cfg.on("p_block")) ci.cancel(); } catch (Throwable ignored) { }
    }

    // Catch-all: with the master switch off, nothing else may enter the engine either.
    @Inject(method = "add(Lnet/minecraft/client/particle/Particle;)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void vulkanextra$add(Particle particle, CallbackInfo ci) {
        try { if (!Cfg.on("particles")) ci.cancel(); } catch (Throwable ignored) { }
    }
}
