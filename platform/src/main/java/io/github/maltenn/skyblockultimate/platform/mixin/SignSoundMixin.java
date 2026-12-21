package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.MenuSounds;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Typing sounds on signs, which is how Hypixel asks for a search or a price; optional. */
@Mixin(AbstractSignEditScreen.class)
abstract class SignSoundMixin {
    @Shadow
    @Final
    private String[] messages;

    @Inject(method = "setMessage(ILjava/lang/String;)V", at = @At("HEAD"), require = 0)
    private void sbu$typed(int line, String text, CallbackInfo ci) {
        String before = line >= 0 && line < messages.length ? messages[line] : null;
        if (before == null || before.equals(text)) {
            return;
        }
        if (text.length() < before.length()) {
            MenuSounds.deleted();
        } else {
            MenuSounds.typed(text.endsWith(" ") && !before.endsWith(" ") ? ' ' : 'a');
        }
    }
}
