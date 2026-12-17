package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.WorldSignals;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
abstract class ClientLevelMixin implements WorldSignals.BlockHookApplied {
    @Inject(method = "setServerVerifiedBlockState", at = @At("HEAD"), require = 0)
    private void sbuObserve(BlockPos pos, BlockState state, int flags, CallbackInfo callback) {
        try {
            if (WorldSignals.watchingBlocks()) {
                WorldSignals.blockChange(((ClientLevel) (Object) this).getBlockState(pos), state, pos);
            }
        } catch (RuntimeException | LinkageError error) {
            WorldSignals.disableChanges(error);
        }
    }
}
