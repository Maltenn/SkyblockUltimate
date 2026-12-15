package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TabListStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws the tab list as our sheet (design-language.md 9.8); optional, the game's tab list otherwise. */
@Mixin(PlayerTabOverlay.class)
abstract class PlayerTabOverlayMixin {
    @Inject(method = "extractContents", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$contents(GuiGraphicsExtractor graphics, int screenWidth, Scoreboard scoreboard, Objective objective,
            CallbackInfo ci) {
        if (TabListStyle.draw(graphics, (PlayerTabOverlay) (Object) this, screenWidth, objective != null)) {
            ci.cancel();
        }
    }
}