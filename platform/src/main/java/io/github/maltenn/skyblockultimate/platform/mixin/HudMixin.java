package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.ui.vanilla.SidebarStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.StyledText;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The scoreboard as our HUD card and the action bar's colours through the server colour table
 * (design-language.md 9.9 and 9.10). Optional: if either hook does not apply, the game draws it.
 */
@Mixin(Hud.class)
abstract class HudMixin {
    @Inject(method = "displayScoreboardSidebar", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$sidebar(GuiGraphicsExtractor graphics, Objective objective, CallbackInfo ci) {
        if (SidebarStyle.draw(graphics, objective)) {
            ci.cancel();
        }
    }

    @ModifyArg(method = "extractOverlayMessage", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;textWithBackdrop(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIII)V"),
            index = 1, require = 0)
    private Component sbu$actionBar(Component message) {
        return StyledText.actionBar(message);
    }
}