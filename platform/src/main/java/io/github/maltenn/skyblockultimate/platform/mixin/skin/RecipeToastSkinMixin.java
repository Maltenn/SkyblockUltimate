package io.github.maltenn.skyblockultimate.platform.mixin.skin;

import io.github.maltenn.skyblockultimate.platform.ui.MenuSkin;
import net.minecraft.client.gui.components.toasts.RecipeToast;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** The recipe toast's dark text, light on our dark panel. */
@Mixin(RecipeToast.class)
abstract class RecipeToastSkinMixin {
    @ModifyConstant(method = "extractRenderState", constant = {@Constant(intValue = 0xFF500050),
        @Constant(intValue = 0xFF000000)})
    private int sbu$color(int color) {
        return MenuSkin.toastColor(color);
    }
}
