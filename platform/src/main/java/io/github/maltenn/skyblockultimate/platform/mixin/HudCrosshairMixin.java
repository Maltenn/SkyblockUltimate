package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.maltenn.skyblockultimate.platform.render.HudFixHook;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.Hud;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Hud.class)
abstract class HudCrosshairMixin implements HudFixHook.Crosshair {
    @ModifyExpressionValue(method = "extractCrosshair", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/CameraType;isFirstPerson()Z"), require = 0)
    private boolean sbu$showBack(boolean first) {
        return first || HudFixHook.backView();
    }

    @WrapOperation(method = "extractCrosshair", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIII)V"), require = 0)
    private void sbu$center(GuiGraphicsExtractor graphics, GuiPipeline pipeline, Identifier sprite,
            int x, int y, int width, int height, Operation<Void> original) {
        boolean pushed = HudFixHook.push(graphics, x, y, width);
        try {
            original.call(graphics, pipeline, sprite, x, y, width, height);
        } finally {
            if (pushed) graphics.pose().popMatrix();
        }
    }

    @WrapOperation(method = "extractCrosshair", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIIIIIII)V"), require = 0)
    private void sbu$progress(GuiGraphicsExtractor graphics, GuiPipeline pipeline, Identifier sprite,
            int width, int height, int u, int v, int x, int y, int fill, int rows, Operation<Void> original) {
        boolean pushed = HudFixHook.push(graphics, x, y, width);
        try {
            original.call(graphics, pipeline, sprite, width, height, u, v, x, y, fill, rows);
        } finally {
            if (pushed) graphics.pose().popMatrix();
        }
    }
}
