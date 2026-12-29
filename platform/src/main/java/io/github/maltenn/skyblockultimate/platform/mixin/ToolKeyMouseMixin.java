package io.github.maltenn.skyblockultimate.platform.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.platform.ToolKeyHook;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The mouse side of {@link ToolKeyKeyboardMixin}. */
@Mixin(MouseHandler.class)
abstract class ToolKeyMouseMixin {
    @Inject(method = "onButton", at = @At("HEAD"), order = 100, require = 0)
    private void sbu$button(long window, MouseButtonInfo button, int action, CallbackInfo ci) {
        ToolKeyHook.event(InputConstants.Type.MOUSE.getOrCreate(button.button()), action);
    }
}
