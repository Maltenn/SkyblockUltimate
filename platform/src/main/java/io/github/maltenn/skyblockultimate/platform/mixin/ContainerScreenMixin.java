package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import io.github.maltenn.skyblockultimate.platform.ui.ContainerStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The chest menu look (design-language.md sections 9.4 and 9.5): the chest texture (two blits) is
 * skipped only when {@link ContainerStyle} drew our panels in its place. If this mixin does not
 * apply, chests stay vanilla and the other container hooks do nothing.
 */
@Mixin(ContainerScreen.class)
abstract class ContainerScreenMixin implements ContainerStyle.Applied {
    @WrapWithCondition(method = "extractBackground", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"))
    private boolean sbu$texture(GuiGraphicsExtractor graphics, GuiPipeline pipeline, Identifier texture, int x, int y,
                                float u, float v, int width, int height, int textureWidth, int textureHeight) {
        return !ContainerStyle.background((AbstractContainerScreen<?>) (Object) this, graphics);
    }
}
