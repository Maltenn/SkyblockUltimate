package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.XpBarHook;
import net.minecraft.client.gui.contextualbar.ExperienceBar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** SkyBlock level progress in the game's experience bar (#492). Optional: without it the bar stays vanilla. */
@Mixin(ExperienceBar.class)
abstract class ExperienceBarMixin {
    @ModifyExpressionValue(method = "extractBackground", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/player/LocalPlayer;experienceProgress:F"), require = 0)
    private float sbu$fill(float vanilla) {
        return XpBarHook.fill(vanilla);
    }
}
