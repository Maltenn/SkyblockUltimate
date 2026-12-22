package io.github.maltenn.skyblockultimate.platform.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.platform.ComboHook;
import io.github.maltenn.skyblockultimate.platform.menu.CursorKeeper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps the cursor between menus ({@link CursorKeeper}): notes where it was before a menu closing
 * grabs and centres the mouse, and puts it back when the next menu releases it. Moves only the
 * local cursor. If this mixin does not apply, menus open with the cursor centred, as in vanilla.
 */
@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow private double xpos;
    @Shadow private double ypos;
    @Shadow private boolean mouseGrabbed;

    /** A side button can end a command key combination ({@link ComboHook}); without this only keys can. */
    @Inject(method = "onButton", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$combo(long window, MouseButtonInfo button, int action, CallbackInfo ci) {
        if (action == InputConstants.PRESS && ComboHook.mouse(button)) ci.cancel();
    }

    @Inject(method = "grabMouse", at = @At("HEAD"))
    private void sbu$rememberCursor(CallbackInfo ci) {
        if (!mouseGrabbed && minecraft.isWindowActive()) {
            CursorKeeper.beforeGrab(xpos, ypos);
        }
    }

    // TAIL is the last return only, so this runs just when the mouse was actually released.
    @Inject(method = "releaseMouse", at = @At("TAIL"))
    private void sbu$restoreCursor(CallbackInfo ci) {
        double[] spot = CursorKeeper.afterRelease();
        if (spot != null) {
            xpos = spot[0];
            ypos = spot[1];
            InputConstants.releaseMouse(minecraft.getWindow(), xpos, ypos);
        }
    }
}
