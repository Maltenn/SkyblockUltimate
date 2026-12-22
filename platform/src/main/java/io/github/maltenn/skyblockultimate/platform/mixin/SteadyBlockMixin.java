package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.maltenn.skyblockultimate.platform.render.SteadyBlockHook;
import net.minecraft.world.level.block.state.BlockBehaviour.BlockStateBase;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockStateBase.class)
abstract class SteadyBlockMixin implements SteadyBlockHook.Applied {
    @ModifyReturnValue(method = "getOffset(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/Vec3;",
            at = @At("RETURN"), require = 0)
    private Vec3 sbu$steadyOffset(Vec3 original) {
        return SteadyBlockHook.offset((BlockStateBase) (Object) this, original);
    }

    @ModifyReturnValue(method = "getSeed(Lnet/minecraft/core/BlockPos;)J", at = @At("RETURN"), require = 0)
    private long sbu$steadySeed(long original) {
        return SteadyBlockHook.seed((BlockStateBase) (Object) this, original);
    }
}
