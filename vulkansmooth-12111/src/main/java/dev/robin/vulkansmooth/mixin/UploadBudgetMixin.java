package dev.robin.vulkansmooth.mixin;

import dev.robin.vulkansmooth.Smooth;
import net.vulkanmod.render.chunk.build.task.CompileResult;
import net.vulkanmod.render.chunk.build.task.TaskDispatcher;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Queue;

/** VulkanMod uploads every finished chunk in one frame. After a teleport or a border crossing that is one huge frame. Spread it over several frames. */
@Mixin(value = TaskDispatcher.class, remap = false)
public abstract class UploadBudgetMixin {
    @Shadow @Final private Queue<CompileResult> compileResults;
    @Shadow private void doSectionUpdate(CompileResult result) { }

    @Inject(method = "updateSections", at = @At("HEAD"), cancellable = true, require = 0)
    private void vs$budget(CallbackInfoReturnable<Boolean> cir) {
        if (!Smooth.uploadBudget || Smooth.level == 0) return;
        int backlog = compileResults.size();
        long budget = backlog > 128 ? 6_000_000L : backlog > 32 ? 3_000_000L : 1_500_000L; // 1.5 / 3 / 6 ms
        long start = System.nanoTime();
        boolean any = false;
        CompileResult r;
        while ((r = compileResults.poll()) != null) {
            any = true;
            doSectionUpdate(r);
            if (System.nanoTime() - start > budget) break;
        }
        cir.setReturnValue(any);
    }
}
