package io.github.maltenn.skyblockultimate.platform.mixin.skin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import io.github.maltenn.skyblockultimate.platform.ui.VanillaSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** A bordered text field's frame; the text, caret and selection stay the game's. */
@Mixin(EditBox.class)
abstract class EditBoxSkinMixin {
    @Shadow
    private boolean isInEditMode() {
        throw new AssertionError();
    }

    @WrapWithCondition(method = "extractWidgetRenderState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
    private boolean sbu$frame(GuiGraphicsExtractor graphics, GuiPipeline pipeline, Identifier sprite, int x, int y,
            int width, int height) {
        return !VanillaSkin.editBox((AbstractWidget) (Object) this, isInEditMode(), graphics);
    }
}
