package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import io.github.maltenn.skyblockultimate.platform.ui.ContainerStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The player inventory look (design-language.md section 9.4): the inventory texture is skipped
 * when {@link ContainerStyle} drew our panel, model recess and wells in its place; the player model,
 * effects and recipe book draw as always on top. Its own label ("Crafting") goes through our label
 * hook. Optional: without it the inventory stays vanilla.
 */
@Mixin(InventoryScreen.class)
abstract class InventoryScreenMixin implements ContainerStyle.Applied {
    @WrapWithCondition(method = "extractBackground", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"))
    private boolean sbu$texture(GuiGraphicsExtractor graphics, GuiPipeline pipeline, Identifier texture, int x, int y,
                                float u, float v, int width, int height, int textureWidth, int textureHeight) {
        return !ContainerStyle.background((AbstractContainerScreen<?>) (Object) this, graphics);
    }

    @Inject(method = "extractLabels", at = @At("HEAD"), cancellable = true)
    private void sbu$labels(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (ContainerStyle.labels((AbstractContainerScreen<?>) (Object) this, graphics)) {
            ci.cancel();
        }
    }
}
