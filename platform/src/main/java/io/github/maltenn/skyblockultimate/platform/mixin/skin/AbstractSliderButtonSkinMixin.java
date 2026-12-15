package io.github.maltenn.skyblockultimate.platform.mixin.skin;

import io.github.maltenn.skyblockultimate.platform.ui.VanillaSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sliders (options volume, FOV and so on): track, fill, thumb and label in one go. */
@Mixin(AbstractSliderButton.class)
abstract class AbstractSliderButtonSkinMixin {
    @Shadow
    protected double value;

    @Shadow
    protected abstract void handleCursor(GuiGraphicsExtractor graphics);

    @Inject(method = "extractWidgetRenderState", at = @At("HEAD"), cancellable = true)
    private void sbu$draw(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (VanillaSkin.slider((AbstractWidget) (Object) this, value, graphics)) {
            handleCursor(graphics);
            ci.cancel();
        }
    }
}
