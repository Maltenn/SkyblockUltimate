package io.github.maltenn.skyblockultimate.platform.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.platform.ToolKeyHook;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tells {@link ToolKeyHook} about every key, before the hooks that may keep one from the game (hence the order): a
 * release nobody told about would be a key that stays down.
 */
@Mixin(KeyboardHandler.class)
abstract class ToolKeyKeyboardMixin {
    @Inject(method = "keyPress", at = @At("HEAD"), order = 100, require = 0)
    private void sbu$key(long window, int action, KeyEvent event, CallbackInfo ci) {
        ToolKeyHook.event(InputConstants.getKey(event), action);
    }
}
