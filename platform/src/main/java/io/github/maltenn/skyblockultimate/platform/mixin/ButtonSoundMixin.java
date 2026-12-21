package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.MenuSounds;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Our click instead of the game's on every button; optional, the game's click otherwise. */
@Mixin(AbstractWidget.class)
abstract class ButtonSoundMixin {
    @Inject(method = "playButtonClickSound", at = @At("HEAD"), cancellable = true, require = 0)
    private static void sbu$click(SoundManager manager, CallbackInfo ci) {
        if (MenuSounds.menus()) {
            MenuSounds.click();
            ci.cancel();
        }
    }
}
