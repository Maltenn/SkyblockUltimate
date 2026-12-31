package io.github.maltenn.skyblockultimate.platform.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.platform.ComboHook;
import io.github.maltenn.skyblockultimate.platform.SwallowedKey;
import io.github.maltenn.skyblockultimate.platform.ui.NpcDialogueHost;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.DebugView;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The NPC dialogue box's keys (issue #179): while the box is on screen and no screen is open,
 * Escape closes the dialogue instead of pausing, and, with "Space advances dialogue" on and its
 * guards met, Space advances it instead of jumping. While it shows answers, a number key gives the one beside it
 * instead of choosing a hotbar slot. Every other press, and every press while a
 * screen is open, goes to the game untouched. Nothing is sent to the server. The last key of a
 * command key combination ({@link ComboHook}) goes to that key alone, and so does Ctrl with Shift on the F3 screen ({@link DebugView}). A key kept from the game
 * stays kept until it is let go ({@link SwallowedKey}). If this mixin does not apply, Escape pauses and Space jumps as
 * always; the box still advances on its own.
 */
@Mixin(KeyboardHandler.class)
abstract class KeyboardHandlerMixin {
    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void sbu$dialogueKeys(long window, int action, KeyEvent event, CallbackInfo ci) {
        NpcDialogueHost.keyHookApplied();
        if (SwallowedKey.GAME.repeat(action, event.key())) {
            ci.cancel();
            return;
        }
        // First, and also with a screen open: there it only notes that the hook works.
        boolean combo = action == InputConstants.PRESS && ComboHook.key(event);
        if (action != InputConstants.PRESS) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.gui.screen() != null) {
            return;
        }
        if (NpcDialogueHost.onKey(event, client.options.keyJump.matches(event)) || combo
                || DebugView.key(event)) {
            SwallowedKey.GAME.swallow(event.key());
            ci.cancel();
        }
    }
}
