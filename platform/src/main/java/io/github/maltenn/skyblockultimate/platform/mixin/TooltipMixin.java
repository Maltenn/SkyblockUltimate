package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TooltipStyle;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Item tooltips are split at 170 gp of the game font before they are drawn; Space Grotesk is narrower, so
 * our tooltip asks for the width that comes to its 200 gp maximum (design-language.md 9.6).
 * Optional: without it lines wrap a little early.
 */
@Mixin(Tooltip.class)
abstract class TooltipMixin {
    @Inject(method = "splitTooltip", at = @At("HEAD"), cancellable = true, require = 0)
    private static void sbu$split(Minecraft minecraft, Component message,
            CallbackInfoReturnable<List<FormattedCharSequence>> cir) {
        int width = TooltipStyle.splitWidth();
        if (width > 0) {
            cir.setReturnValue(minecraft.font.split(message, width));
        }
    }
}