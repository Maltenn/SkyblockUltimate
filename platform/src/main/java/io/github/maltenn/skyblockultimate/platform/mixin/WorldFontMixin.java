package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.maltenn.skyblockultimate.platform.world.WorldFont;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.feature.GizmoFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Places the names we draw in the world in our own font. The game's marker text takes no font. */
@Mixin(GizmoFeatureRenderer.class)
abstract class WorldFontMixin implements WorldFont.Applied {
    @WrapOperation(method = "buildTexts", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Font;prepareText(Ljava/lang/String;FFIZI)"
                    + "Lnet/minecraft/client/gui/Font$PreparedText;"))
    private Font.PreparedText sbu$ourFont(Font font, String text, float x, float y, int color, boolean shadow, int background,
            Operation<Font.PreparedText> place) {
        Font.PreparedText ours = WorldFont.letters(font, text, x, y, color);
        return ours != null ? ours : place.call(font, text, x, y, color, shadow, background);
    }
}
