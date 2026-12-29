package io.github.maltenn.skyblockultimate.platform.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.platform.ToolKeyHook;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps a farming key's press from the other things bound to the same key ({@link ToolKeyHook}), so one press stays one
 * action. A release always reaches the game. {@code isDown} is left alone, because the game's toggle keys read it.
 * Optional: without it the farming keys do nothing.
 */
@Mixin(KeyMapping.class)
abstract class ToolKeyMappingMixin implements ToolKeyHook.Applied {
    @Inject(method = "set", at = @At("HEAD"), cancellable = true, require = 0)
    private static void sbu$press(InputConstants.Key key, boolean down, CallbackInfo ci) {
        if (down && ToolKeyHook.take(key)) ci.cancel();
    }

    @Inject(method = "click", at = @At("HEAD"), cancellable = true, require = 0)
    private static void sbu$click(InputConstants.Key key, CallbackInfo ci) {
        if (ToolKeyHook.taken(key)) ci.cancel();
    }

    @Inject(method = "releaseAll", at = @At("TAIL"), require = 0)
    private static void sbu$screenOpened(CallbackInfo ci) {
        ToolKeyHook.ended();
    }

    @Inject(method = "setAll", at = @At("TAIL"), require = 0)
    private static void sbu$screenClosed(CallbackInfo ci) {
        ToolKeyHook.restored();
    }
}
