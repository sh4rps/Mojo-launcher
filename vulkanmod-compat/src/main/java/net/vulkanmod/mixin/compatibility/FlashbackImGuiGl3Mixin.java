package net.vulkanmod.mixin.compatibility;

import org.apache.logging.log4j.LogManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * compat: Flashback (1.21.x) draws its editor UI with a raw OpenGL ImGui backend. VulkanMod has no OpenGL context,
 * so the first glGetString() kills the JVM ("FATAL ERROR in native method: No context is current").
 * This turns that backend into a no-op: the game survives and replays can still be recorded/played,
 * but the Flashback editor UI is not drawn while VulkanMod is the renderer.
 */
@Mixin(targets = "com.moulberry.flashback.editor.ui.CustomImGuiImplGl3", remap = false)
public class FlashbackImGuiGl3Mixin {
    private static boolean compat$warned;

    private static void compat$warn() {
        if (!compat$warned) {
            compat$warned = true;
            LogManager.getLogger("VulkanMod").warn("[compat] Flashback's OpenGL ImGui backend is disabled (VulkanMod has no OpenGL context). Editor UI will not be drawn.");
        }
    }

    @Inject(method = "init()Z", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void compat$init0(CallbackInfoReturnable<Boolean> cir) { compat$warn(); cir.setReturnValue(true); }

    @Inject(method = "init(Ljava/lang/String;)Z", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void compat$init1(String glsl, CallbackInfoReturnable<Boolean> cir) { compat$warn(); cir.setReturnValue(true); }

    @Inject(method = "shutdown", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void compat$shutdown(CallbackInfo ci) { ci.cancel(); }

    @Inject(method = "newFrame", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void compat$newFrame(CallbackInfo ci) { ci.cancel(); }

    @Inject(method = "renderDrawData", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void compat$render(@Coerce Object drawData, CallbackInfo ci) { ci.cancel(); }

    @Inject(method = "updateFontsTexture", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void compat$fonts(CallbackInfo ci) { ci.cancel(); }

    @Inject(method = "destroyFontsTexture", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void compat$destroyFonts(CallbackInfo ci) { ci.cancel(); }

    @Inject(method = "destroyDeviceObjects", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void compat$destroyDev(CallbackInfo ci) { ci.cancel(); }
}
