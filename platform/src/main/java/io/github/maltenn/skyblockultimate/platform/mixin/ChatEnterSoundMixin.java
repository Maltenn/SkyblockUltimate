package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.MenuSounds;
import net.minecraft.client.gui.screens.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The Enter key's own typing sound when a chat line is sent; optional. */
@Mixin(ChatScreen.class)
abstract class ChatEnterSoundMixin {
    @Inject(method = "handleChatInput", at = @At("HEAD"), require = 0)
    private void sbu$entered(String text, boolean remember, CallbackInfo ci) {
        MenuSounds.entered();
    }
}
