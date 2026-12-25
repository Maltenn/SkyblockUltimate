package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.MenuSounds;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.CharacterEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Typing sounds in the game's text fields (chat, search, and since 26.4 each line of a sign): only for keys the field took; optional. */
@Mixin(EditBox.class)
abstract class EditBoxSoundMixin {
    @Shadow
    private String value;

    @Inject(method = "charTyped", at = @At("RETURN"), require = 0)
    private void sbu$typed(CharacterEvent event, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ()) {
            MenuSounds.typed(event.codepoint());
        }
    }

    @Inject(method = "deleteText", at = @At("HEAD"), require = 0)
    private void sbu$deleted(int direction, boolean word, CallbackInfo ci) {
        if (!value.isEmpty()) {
            MenuSounds.deleted();
        }
    }
}
