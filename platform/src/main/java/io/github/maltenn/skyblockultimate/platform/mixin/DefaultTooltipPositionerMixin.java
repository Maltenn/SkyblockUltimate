package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.item.TooltipScrollHost;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import org.joml.Vector2ic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DefaultTooltipPositioner.class)
abstract class DefaultTooltipPositionerMixin implements TooltipScrollHost.PositionerApplied {
    @Inject(method = "positionTooltip(IIIIII)Lorg/joml/Vector2ic;", at = @At("RETURN"), cancellable = true, require = 0)
    private void sbu$place(int screenW, int screenH, int x, int y, int width, int height,
            CallbackInfoReturnable<Vector2ic> cir) {
        try {
            Vector2ic moved = TooltipScrollHost.place(cir.getReturnValue(), screenW, screenH, width, height);
            if (moved != cir.getReturnValue()) cir.setReturnValue(moved);
        } catch (RuntimeException | LinkageError error) {
            TooltipScrollHost.fail();
        }
    }
}
