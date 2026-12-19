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
 * Item tooltips are split at 170 gp of the game font before they are drawn; our card wraps lore
 * itself, in the font it is drawn in (design-language.md 9.6), so it asks for whole lines.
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