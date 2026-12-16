package io.github.maltenn.skyblockultimate.platform.mixin.skin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import io.github.maltenn.skyblockultimate.platform.ui.VanillaSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.FocusableTextWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Group headers inside option lists ("Display" in Video Settings, "Movement" in Key Binds): Space Grotesk
 * Medium instead of the bold, underlined game font. Only the drawing changes; focus and narration
 * stay the widget's.
 */
@Mixin(targets = {
        "net.minecraft.client.gui.components.OptionsList$HeaderEntry",
        "net.minecraft.client.gui.screens.options.controls.KeyBindsList$CategoryEntry"})
abstract class ListHeaderSkinMixin {
    @WrapWithCondition(method = "extractContent", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/FocusableTextWidget;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
    private boolean sbu$header(FocusableTextWidget header, GuiGraphicsExtractor graphics) {
        return !VanillaSkin.listHeader(header, graphics);
    }
}
