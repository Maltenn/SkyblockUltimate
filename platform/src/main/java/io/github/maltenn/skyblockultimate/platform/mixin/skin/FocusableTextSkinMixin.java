package io.github.maltenn.skyblockultimate.platform.mixin.skin;

import io.github.maltenn.skyblockultimate.platform.ui.VanillaSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.FocusableTextWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Messages in a box ("Saving world", "Out of memory") on our panel, and World Options' group headers. */
@Mixin(FocusableTextWidget.class)
abstract class FocusableTextSkinMixin {
    @Inject(method = "extractWidgetRenderState", at = @At("HEAD"), cancellable = true)
    private void sbu$heading(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (VanillaSkin.heading((AbstractWidget) (Object) this, graphics)) {
            ci.cancel();
        }
    }

    @ModifyArg(method = "extractWidgetRenderState", index = 4, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"))
    private int sbu$box(int color) {
        return VanillaSkin.boxColor(color, false, false);
    }

    @ModifyArg(method = "extractWidgetRenderState", index = 4, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;outline(IIIII)V"))
    private int sbu$frame(int color) {
        return VanillaSkin.boxColor(color, true, ((AbstractWidget) (Object) this).isFocused());
    }
}
