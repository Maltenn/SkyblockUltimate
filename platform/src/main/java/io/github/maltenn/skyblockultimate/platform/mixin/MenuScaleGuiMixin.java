package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.maltenn.skyblockultimate.platform.item.MenuScaleHook;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Gui.class)
abstract class MenuScaleGuiMixin implements MenuScaleHook.MenuApplied {
    // Apply after Fabric's default-order wrapper so our pose encloses both screen events.
    @WrapOperation(method = "extractRenderState", order = 1100, require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;extractRenderStateWithTooltipAndSubtitles("
                    + "Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
    private void sbu$draw(Screen screen, GuiGraphicsExtractor graphics, Operation<Void> original) {
        float f = MenuScaleHook.factor(screen);
        if (f == 1 || !MenuScaleHook.push(graphics, f, false)) {
            original.call(screen, graphics);
            return;
        }
        try {
            original.call(screen, graphics);
        } finally {
            MenuScaleHook.pop(graphics, false);
        }
    }

    @WrapOperation(method = "setScreen", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;init(II)V"))
    private void sbu$layout(Screen screen, int w, int h, Operation<Void> original) {
        int[] size = MenuScaleHook.layout(screen, w, h);
        original.call(screen, size[0], size[1]);
    }
}
