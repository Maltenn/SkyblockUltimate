package io.github.maltenn.skyblockultimate.platform.mixin.skin;

import io.github.maltenn.skyblockultimate.platform.ui.VanillaMenus;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.PlainTextButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The title screen's copyright link, in our footer style. */
@Mixin(PlainTextButton.class)
abstract class PlainTextButtonSkinMixin {
    @Inject(method = "extractContents", at = @At("HEAD"), cancellable = true)
    private void sbu$draw(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (VanillaMenus.copyright((AbstractWidget) (Object) this, graphics)) {
            ci.cancel();
        }
    }
}
