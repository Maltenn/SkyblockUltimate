package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The frost around the screen of a freezing player. Without this hook the game draws it as always. */
@Mixin(Hud.class)
abstract class FrostOverlayMixin implements RenderLimitHook.FrostApplied {
    @ModifyExpressionValue(method = "extractCameraOverlays", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;getPercentFrozen()F"), require = 0)
    private float sbu$frost(float frozen) {
        return RenderLimitHook.frost(frozen);
    }
}
