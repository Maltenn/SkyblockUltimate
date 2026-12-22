package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.maltenn.skyblockultimate.core.item.MenuScaleMath;
import io.github.maltenn.skyblockultimate.platform.item.MenuScaleHook;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;
import org.joml.Quaternionfc;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GuiGraphicsExtractor.class)
abstract class MenuScaleExtractorMixin implements MenuScaleHook.ExtractorApplied {
    @ModifyReturnValue(method = "guiWidth", at = @At("RETURN"), require = 0)
    private int sbu$width(int value) { return MenuScaleHook.width(value); }

    @ModifyReturnValue(method = "guiHeight", at = @At("RETURN"), require = 0)
    private int sbu$height(int value) { return MenuScaleHook.height(value); }

    @WrapOperation(method = "lambda$setTooltipForNextFrameInternal$0", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;tooltip(Lnet/minecraft/client/gui/Font;"
                    + "Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;"
                    + "Lnet/minecraft/resources/Identifier;I)V"))
    private void sbu$tooltip(GuiGraphicsExtractor g, Font font, List<ClientTooltipComponent> lines,
            int x, int y, ClientTooltipPositioner positioner, Identifier style, int gap, Operation<Void> original) {
        double from = MenuScaleHook.frame();
        double to = MenuScaleHook.tooltip(font, lines, gap);
        if (from == to || !MenuScaleHook.push(g, to, true)) {
            original.call(g, font, lines, x, y, positioner, style, gap);
            return;
        }
        try {
            original.call(g, font, lines, MenuScaleMath.anchor(x, from, to), MenuScaleMath.anchor(y, from, to),
                    positioner, style, gap);
        } finally {
            MenuScaleHook.pop(g, true);
        }
    }

    @WrapMethod(method = "entity", require = 0)
    private void sbu$entity(EntityRenderState state, float scale, Vector3fc offset, Quaternionfc rotation, Quaternionfc camera,
            int x0, int y0, int x1, int y1, Operation<Void> original) {
        if (MenuScaleHook.frame() != 1) {
            try {
                // Axis-aligned pose. Expand transformPosition directly to avoid temporary vectors.
                var pose = ((GuiGraphicsExtractor) (Object) this).pose();
                float sx = pose.m00(), sy = pose.m11(), tx = pose.m20(), ty = pose.m21();
                x0 = Math.round(x0 * sx + tx);
                x1 = Math.round(x1 * sx + tx);
                y0 = Math.round(y0 * sy + ty);
                y1 = Math.round(y1 * sy + ty);
                scale *= sx;
                MenuScaleHook.entity(x0, y0, x1, y1);
            } catch (RuntimeException | LinkageError failure) {
                MenuScaleHook.fail(false);
            }
        }
        original.call(state, scale, offset, rotation, camera, x0, y0, x1, y1);
    }

    @WrapMethod(method = "skin", require = 0)
    private void sbu$skin(Model.Simple model, Identifier texture, float scale, float rx, float ry, float pivot,
            int x0, int y0, int x1, int y1, Operation<Void> original) {
        if (MenuScaleHook.frame() != 1) {
            try {
                // Axis-aligned pose. Expand transformPosition directly to avoid temporary vectors.
                var pose = ((GuiGraphicsExtractor) (Object) this).pose();
                float sx = pose.m00(), sy = pose.m11(), tx = pose.m20(), ty = pose.m21();
                x0 = Math.round(x0 * sx + tx);
                x1 = Math.round(x1 * sx + tx);
                y0 = Math.round(y0 * sy + ty);
                y1 = Math.round(y1 * sy + ty);
                scale *= sx;
            } catch (RuntimeException | LinkageError failure) {
                MenuScaleHook.fail(false);
            }
        }
        original.call(model, texture, scale, rx, ry, pivot, x0, y0, x1, y1);
    }
}
