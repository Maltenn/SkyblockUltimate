package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.maltenn.skyblockultimate.platform.render.UnseenWork;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.AbstractSignRenderer;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Leaves out the empty lines of a sign. */
@Mixin(AbstractSignRenderer.class)
abstract class SignLinesMixin implements UnseenWork.SignApplied {
    @WrapWithCondition(method = "submitSignText", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitText"
                    + "(Lcom/mojang/blaze3d/vertex/PoseStack;FFLnet/minecraft/util/FormattedCharSequence;Z"
                    + "Lnet/minecraft/client/gui/Font$DisplayMode;IIII)V"))
    private boolean sbu$line(SubmitNodeCollector collector, PoseStack pose, float x, float y,
                             FormattedCharSequence line, boolean shadow, Font.DisplayMode mode, int light, int color,
                             int background, int outline) {
        return !UnseenWork.emptyLine(line);
    }
}
