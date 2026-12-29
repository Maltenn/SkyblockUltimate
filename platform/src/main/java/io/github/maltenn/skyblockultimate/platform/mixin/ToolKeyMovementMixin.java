package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.maltenn.skyblockultimate.platform.ToolKeyHook;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Where the game reads its movement keys, once a tick: a farming key counts beside them ({@link ToolKeyHook}). */
@Mixin(KeyboardInput.class)
abstract class ToolKeyMovementMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;isDown()Z"), require = 0)
    private boolean sbu$farmingKey(KeyMapping mapping, Operation<Boolean> original) {
        boolean ours = ToolKeyHook.moving(mapping);
        return original.call(mapping) || ours;
    }
}
