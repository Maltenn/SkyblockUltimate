package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.maltenn.skyblockultimate.platform.ui.TextCopies;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Places the letters of an outlined text once for all its copies. Without it each copy places its own, as the game does. */
@Mixin(GuiTextRenderState.class)
abstract class TextCopiesMixin {
    @WrapOperation(method = "ensurePrepared", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Font;prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)"
                    + "Lnet/minecraft/client/gui/Font$PreparedText;"), require = 0)
    private Font.PreparedText sbu$copies(Font font, FormattedCharSequence text, float x, float y, int color,
            boolean shadow, boolean includeEmpty, int background, Operation<Font.PreparedText> place) {
        if (!TextCopies.on()) return place.call(font, text, x, y, color, shadow, includeEmpty, background);
        Font.PreparedText known = TextCopies.known(font, text, x, y, color, shadow, includeEmpty, background);
        return known != null ? known : TextCopies.keep(place.call(font, text, x, y, color, shadow, includeEmpty, background),
                font, text, x, y, color, shadow, includeEmpty, background);
    }
}
