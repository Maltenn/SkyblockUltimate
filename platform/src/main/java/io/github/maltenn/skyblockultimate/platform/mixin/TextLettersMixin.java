package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.maltenn.skyblockultimate.platform.render.UnseenWork;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.feature.TextFeatureRenderer;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Places the letters of an unchanged line of text in the world once instead of every frame. */
@Mixin(TextFeatureRenderer.class)
abstract class TextLettersMixin implements UnseenWork.LettersApplied {
    @WrapOperation(method = "renderText", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Font;prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)"
                    + "Lnet/minecraft/client/gui/Font$PreparedText;"))
    private static Font.PreparedText sbu$letters(Font font, FormattedCharSequence line, float x, float y, int color,
            boolean shadow, boolean includeEmpty, int background, Operation<Font.PreparedText> place) {
        if (includeEmpty || !UnseenWork.keepsLetters()) {
            return place.call(font, line, x, y, color, shadow, includeEmpty, background);
        }
        return UnseenWork.letters(font, line, x, y, color, shadow, background,
                () -> place.call(font, line, x, y, color, shadow, false, background));
    }
}
