package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.maltenn.skyblockultimate.platform.render.HudFixHook;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Hud.class)
abstract class HudHeartMixin implements HudFixHook.Hearts {
    @ModifyExpressionValue(method = "extractPlayerHealth", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;getAbsorptionAmount()F"), require = 0)
    private float sbu$compact(float amount, GuiGraphicsExtractor graphics) {
        return HudFixHook.absorption(amount, graphics);
    }

    @ModifyArg(method = "extractPlayerHealth", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Hud;extractHearts(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/world/entity/player/Player;IIIIFIIIZ)V"),
            index = 5, require = 0)
    private int sbu$wave(int index) {
        return HudFixHook.motion(index, -1, null);
    }

    @ModifyExpressionValue(method = "extractHearts", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/util/RandomSource;nextInt(I)I"), require = 0)
    private int sbu$shake(int offset, GuiGraphicsExtractor graphics, Player player) {
        return HudFixHook.motion(offset, 0, player);
    }
}
