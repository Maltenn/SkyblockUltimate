package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.maltenn.skyblockultimate.platform.render.BreakCrackHook;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The number of a crack picture only. The game's own progress is read, never written. */
@Mixin(LevelExtractor.class)
abstract class BreakCrackMixin implements BreakCrackHook.Applied {
    @ModifyExpressionValue(method = "extractBlockDestroyAnimation", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/BlockDestructionProgress;getProgress()I"), require = 0)
    private int sbu$crack(int server, @Local BlockPos at) {
        return BreakCrackHook.stage(at, server);
    }
}
