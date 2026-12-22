package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.maltenn.skyblockultimate.platform.item.MenuScaleHook;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MouseHandler.class)
abstract class MenuScaleMouseMixin implements MenuScaleHook.MouseApplied {
    @ModifyReturnValue(method = "getScaledXPos(Lcom/mojang/blaze3d/platform/Window;D)D", at = @At("RETURN"), require = 0)
    private static double sbu$mouseX(double gui) { return MenuScaleHook.mouse(gui); }

    @ModifyReturnValue(method = "getScaledYPos(Lcom/mojang/blaze3d/platform/Window;D)D", at = @At("RETURN"), require = 0)
    private static double sbu$mouseY(double gui) { return MenuScaleHook.mouse(gui); }
}
