package io.github.maltenn.skyblockultimate.platform.mixin.skin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.maltenn.skyblockultimate.platform.ui.MenuSkin;
import net.minecraft.client.gui.Font;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Toasts (advancements, recipes, system notes) in our font. */
@Mixin(targets = "net.minecraft.client.gui.components.toasts.ToastManager$ToastInstance")
abstract class ToastSkinMixin {
    @ModifyExpressionValue(method = "extractRenderState", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/Minecraft;font:Lnet/minecraft/client/gui/Font;"))
    private Font sbu$font(Font font) {
        return MenuSkin.toastFont(font);
    }
}
