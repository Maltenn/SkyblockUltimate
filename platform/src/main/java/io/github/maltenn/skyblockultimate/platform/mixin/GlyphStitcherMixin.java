package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.maltenn.skyblockultimate.platform.ui.OwnTextPipeline;
import net.minecraft.client.gui.font.GlyphRenderTypes;
import net.minecraft.client.gui.font.GlyphStitcher;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Our own fonts are drawn with our own shader ({@link OwnTextPipeline}); optional, the game's otherwise. */
@Mixin(GlyphStitcher.class)
abstract class GlyphStitcherMixin {
    @WrapOperation(method = "stitch", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/font/GlyphRenderTypes;createForGrayscaleTexture(Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/gui/font/GlyphRenderTypes;"),
            require = 0)
    private GlyphRenderTypes sbu$ownFonts(Identifier sheet, Operation<GlyphRenderTypes> original) {
        return OwnTextPipeline.of(sheet, original.call(sheet));
    }
}
