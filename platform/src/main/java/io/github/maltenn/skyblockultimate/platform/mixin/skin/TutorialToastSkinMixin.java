package io.github.maltenn.skyblockultimate.platform.mixin.skin;

import io.github.maltenn.skyblockultimate.platform.ui.MenuSkin;
import net.minecraft.client.gui.components.toasts.TutorialToast;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** The first hints of a new game ("Open your inventory"): dark text light on our dark panel, and the bar in our colours. */
@Mixin(TutorialToast.class)
abstract class TutorialToastSkinMixin {
    @ModifyConstant(method = "<init>", constant = @Constant(intValue = 0xFF500050))
    private int sbu$title(int color) {
        return MenuSkin.toastColor(color);
    }

    @ModifyConstant(method = "extractRenderState", constant = {@Constant(intValue = 0xFF000000),
        @Constant(intValue = 0xFFFFFFFF), @Constant(intValue = 0xFF005500), @Constant(intValue = 0xFF550000)})
    private int sbu$color(int color) {
        return MenuSkin.toastColor(color);
    }
}
