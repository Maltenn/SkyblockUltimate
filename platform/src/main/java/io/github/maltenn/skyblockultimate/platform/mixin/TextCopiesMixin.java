package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.ui.TextCopies;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Lets the copies of an outlined text share their letters. Without it each copy places its own, as the game does. */
@Mixin(GuiTextRenderState.class)
abstract class TextCopiesMixin implements TextCopies.Copy {
    @Shadow @Final private Font font;
    @Shadow @Final private FormattedCharSequence text;
    @Shadow @Final public Matrix3x2fc pose;
    @Shadow @Final private int x;
    @Shadow @Final private int y;
    @Shadow @Final private int color;
    @Shadow @Final private int backgroundColor;
    @Shadow @Final private boolean dropShadow;
    @Shadow @Final private boolean includeEmpty;
    @Shadow @Final public ScreenRectangle scissor;
    @Shadow private Font.PreparedText preparedText;
    @Shadow private ScreenRectangle bounds;

    @Override
    public boolean sbu$take(GuiTextRenderState other) {
        TextCopiesMixin from = (TextCopiesMixin) (Object) other;
        if (preparedText != null || from.preparedText == null || font != from.font || text != from.text || x != from.x
                || y != from.y || color != from.color || backgroundColor != from.backgroundColor
                || dropShadow != from.dropShadow || includeEmpty != from.includeEmpty) return false;
        preparedText = from.preparedText;
        // As ensurePrepared does it: where the letters lie on the screen is each copy's own.
        ScreenRectangle size = preparedText.bounds();
        if (size != null) {
            size = size.transformMaxBounds(pose);
            bounds = scissor != null ? scissor.intersection(size) : size;
        }
        return true;
    }
}
