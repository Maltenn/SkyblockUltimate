package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.render.DropOutlineHook;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
abstract class DropSightMixin implements DropOutlineHook.Changes {
    @Inject(method = "setBlocksDirty", at = @At("HEAD"), require = 0)
    private void sbu$block(BlockPos pos, BlockState oldState, BlockState newState, CallbackInfo info) {
        DropOutlineHook.changed(pos);
    }

    @Inject(method = {"onChunkLoaded", "unload"}, at = @At("HEAD"), require = 0)
    private void sbu$chunks(CallbackInfo info) {
        DropOutlineHook.changed(null);
    }
}
