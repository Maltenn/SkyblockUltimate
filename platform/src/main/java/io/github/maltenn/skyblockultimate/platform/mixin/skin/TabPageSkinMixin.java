package io.github.maltenn.skyblockultimate.platform.mixin.skin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import io.github.maltenn.skyblockultimate.platform.ui.VanillaSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Statistics and Create World draw the line over their buttons themselves. */
@Mixin({StatsScreen.class, CreateWorldScreen.class})
abstract class TabPageSkinMixin {
    @WrapWithCondition(method = "extractRenderState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"))
    private boolean sbu$footer(GuiGraphicsExtractor graphics, GuiPipeline pipeline, Identifier texture, int x, int y,
            float u, float v, int width, int height, int textureWidth, int textureHeight) {
        return !VanillaSkin.footerSeparator(y, width, graphics);
    }
}
