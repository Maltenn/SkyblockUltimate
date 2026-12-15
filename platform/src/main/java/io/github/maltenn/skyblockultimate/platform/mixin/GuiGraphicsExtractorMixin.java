package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TooltipStyle;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws tooltips in our style (design-language.md 9.6). Optional: if it does not apply, or our
 * tooltip declines (custom tooltip style, our look off, an error), the game draws the tooltip.
 */
@Mixin(GuiGraphicsExtractor.class)
abstract class GuiGraphicsExtractorMixin {
    @Inject(method = "tooltip", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$tooltip(Font font, List<ClientTooltipComponent> lines, int xo, int yo,
            ClientTooltipPositioner positioner, Identifier style, int linesBeforeExtraSpace, CallbackInfo ci) {
        if (TooltipStyle.draw((GuiGraphicsExtractor) (Object) this, font, lines, xo, yo, positioner, style)) {
            ci.cancel();
        }
    }
}