package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.DebugView;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import net.minecraft.client.gui.components.debug.DebugColumn;
import net.minecraft.client.gui.components.debug.DebugGroupContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The F3 screen in our look: the game collects its groups, other mods' included, and {@link DebugView} draws them.
 * If either hook does not apply, the game draws its own as ever.
 */
@Mixin(DebugScreenOverlay.class)
abstract class DebugScreenMixin {
    @WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/debug/DebugColumn;add(Lnet/minecraft/client/gui/components/debug/DebugGroupContents;Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;I)V"),
            require = 0)
    private void sbu$take(DebugColumn column, DebugGroupContents contents, GuiGraphicsExtractor graphics, Font font,
            int width, Operation<Void> original) {
        if (!DebugView.take(contents)) {
            original.call(column, contents, graphics, font, width);
        }
    }

    /** After the charts, back in the screen's own scale. */
    @Inject(method = "extractRenderState", at = @At(value = "INVOKE",
            target = "Lorg/joml/Matrix3x2fStack;popMatrix()Lorg/joml/Matrix3x2fStack;", shift = At.Shift.AFTER), require = 0)
    private void sbu$draw(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        DebugView.draw(graphics, (DebugScreenOverlay) (Object) this);
    }
}
