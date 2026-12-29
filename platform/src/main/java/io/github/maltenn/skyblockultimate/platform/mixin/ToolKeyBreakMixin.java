package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.maltenn.skyblockultimate.platform.ToolKeyHook;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Where the game reads its attack key: the farming key for breaking counts beside it ({@link ToolKeyHook}). What the game
 * then does, and every guard of ours on it, is the same as for a click.
 */
@Mixin(Minecraft.class)
abstract class ToolKeyBreakMixin {
    @WrapOperation(method = "handleKeybinds", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/KeyMapping;consumeClick()Z"), require = 0)
    private boolean sbu$farmingClick(KeyMapping mapping, Operation<Boolean> original) {
        return original.call(mapping) || ToolKeyHook.clicked(mapping);
    }

    @WrapOperation(method = "handleKeybinds", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/KeyMapping;isDown()Z"), require = 0)
    private boolean sbu$farmingBreak(KeyMapping mapping, Operation<Boolean> original) {
        return original.call(mapping) || ToolKeyHook.breaking(mapping);
    }
}
