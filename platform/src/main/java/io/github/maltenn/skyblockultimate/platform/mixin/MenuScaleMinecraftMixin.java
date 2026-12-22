package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.maltenn.skyblockultimate.platform.item.MenuScaleHook;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
abstract class MenuScaleMinecraftMixin implements MenuScaleHook.LayoutApplied {
    @WrapOperation(method = "resizeGui", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;resize(II)V"))
    private void sbu$layout(Screen screen, int w, int h, Operation<Void> original) {
        int[] size = MenuScaleHook.layout(screen, w, h);
        original.call(screen, size[0], size[1]);
    }
}
