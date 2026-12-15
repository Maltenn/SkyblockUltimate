package io.github.maltenn.skyblockultimate.platform.mixin.skin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import io.github.maltenn.skyblockultimate.platform.ui.VanillaSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** The checkbox's box; its label stays the game's. */
@Mixin(Checkbox.class)
abstract class CheckboxSkinMixin {
    @Shadow
    private boolean selected;

    @WrapWithCondition(method = "extractContents", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIIII)V"))
    private boolean sbu$box(GuiGraphicsExtractor graphics, GuiPipeline pipeline, Identifier sprite, int x, int y, int width,
            int height, int color) {
        return !VanillaSkin.checkbox((AbstractWidget) (Object) this, selected, x, y, width, graphics);
    }
}
