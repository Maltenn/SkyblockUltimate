package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
abstract class BlockEffectsMixin implements RenderLimitHook.BlockEffectsApplied {
    @Inject(method = "addDestroyBlockEffect", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbuBurst(BlockPos pos, BlockState state, CallbackInfo ci) {
        if (!RenderLimitHook.mayBlockBurst(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)) ci.cancel();
    }

    // The caller owns the sound. Only intercept its particle helper.
    @Inject(method = "addBreakingParticles", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbuCrack(BlockPos pos, Direction face, BlockState state, CallbackInfo ci) {
        if (!RenderLimitHook.mayCrack()) ci.cancel();
    }
}
