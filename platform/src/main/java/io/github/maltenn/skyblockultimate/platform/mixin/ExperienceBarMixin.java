package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.XpBarHook;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.contextualbar.ExperienceBar;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** SkyBlock level progress in the game's experience bar (#492), and the bar in the style of health and mana (round 17). Optional: without it the bar stays vanilla. */
@Mixin(ExperienceBar.class)
abstract class ExperienceBarMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$matching(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        var player = minecraft.player;
        if (player != null && player.getXpNeededForNextLevel() > 0
                && XpBarHook.draw(graphics, player.experienceProgress, player.experienceLevel)) {
            ci.cancel();
        }
    }

    @ModifyExpressionValue(method = "extractBackground", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/player/LocalPlayer;experienceProgress:F"), require = 0)
    private float sbu$fill(float vanilla) {
        return XpBarHook.fill(vanilla);
    }
}
