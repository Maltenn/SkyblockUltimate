package io.github.maltenn.skyblockultimate.platform.mixin.skin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import io.github.maltenn.skyblockultimate.platform.ui.VanillaSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.WorldOptionsScreen;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** World Options draws the dark texture behind its page itself. */
@Mixin(WorldOptionsScreen.class)
abstract class WorldOptionsSkinMixin {
    @WrapWithCondition(method = "extractMenuBackground", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"))
    private boolean sbu$page(GuiGraphicsExtractor graphics, GuiPipeline pipeline, Identifier texture, int x, int y,
            float u, float v, int width, int height, int textureWidth, int textureHeight) {
        return !VanillaSkin.listPage(y, width, height, graphics);
    }
}
