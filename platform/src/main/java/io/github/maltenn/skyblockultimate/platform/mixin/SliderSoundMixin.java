package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.MenuSounds;
import net.minecraft.client.gui.components.AbstractSliderButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A soft tick for every few percent the game's own sliders move; optional. */
@Mixin(AbstractSliderButton.class)
abstract class SliderSoundMixin {
    @Shadow
    protected double value;
    @Unique
    private int sbu$step = Integer.MIN_VALUE;

    @Inject(method = "setValue(D)V", at = @At("TAIL"), require = 0)
    private void sbu$slide(double requested, CallbackInfo ci) {
        int step = (int) Math.round(value * 40);
        if (step != sbu$step) {
            sbu$step = step;
            MenuSounds.slide();
        }
    }
}
