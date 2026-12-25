package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.maltenn.skyblockultimate.platform.ui.ClearItems;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.state.gui.GuiItemRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Copies an item's picture to the screen in the opacity it was handed in with. */
@Mixin(GuiRenderer.class)
abstract class ClearItemCopyMixin implements ClearItems.Copied {
    @ModifyExpressionValue(method = "submitBlitFromItemAtlas", at = @At(value = "CONSTANT", args = "intValue=-1"), require = 0)
    private int sbu$seeThrough(int white, @Local(argsOnly = true) GuiItemRenderState item) {
        return ClearItems.color(white, item);
    }
}
