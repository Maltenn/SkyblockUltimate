package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.render.BlockLookHook;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(BlockStateModelSet.class)
abstract class BlockLookMixin implements BlockLookHook.Applied {
    @ModifyVariable(method = "get", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private BlockState sbu$carpet(BlockState state) {
        return BlockLookHook.modelState(state);
    }
}
