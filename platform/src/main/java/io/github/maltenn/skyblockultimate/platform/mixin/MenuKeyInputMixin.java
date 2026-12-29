package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.item.MenuKeyHost;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * An arrow key makes the game forget whether the player used the mouse or the keyboard before it. {@link MenuKeyHost} has
 * to know. Optional: without it a menu key leaves a menu alone as soon as a slot has the focus.
 */
@Mixin(KeyboardHandler.class)
abstract class MenuKeyInputMixin {
    @Inject(method = "keyPress", at = @At("HEAD"), order = 100, require = 0)
    private void sbu$before(long window, int action, KeyEvent event, CallbackInfo ci) {
        MenuKeyHost.before(Minecraft.getInstance().getLastInputType());
    }
}
