package io.github.maltenn.skyblockultimate.platform.mixin.skin;

import io.github.maltenn.skyblockultimate.platform.ui.VanillaSkin;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every vanilla button's background and label (Button, cycle buttons, icon buttons). */
@Mixin(AbstractButton.class)
abstract class AbstractButtonSkinMixin {
    @Inject(method = "extractDefaultSprite", at = @At("HEAD"), cancellable = true)
    private void sbu$sprite(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (VanillaSkin.button((AbstractWidget) (Object) this, graphics)) {
            ci.cancel();
        }
    }

    @Inject(method = "extractDefaultLabel", at = @At("HEAD"), cancellable = true)
    private void sbu$label(ActiveTextCollector output, CallbackInfo ci) {
        if (VanillaSkin.label((AbstractWidget) (Object) this, 2)) {
            ci.cancel();
        }
    }
}
