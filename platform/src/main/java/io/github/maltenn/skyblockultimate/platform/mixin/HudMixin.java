package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ActionBarStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.SidebarStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.StyledText;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The scoreboard as our HUD card and the action bar's colours through the server colour table
 * (design-language.md 9.9 and 9.10; the action bar on our backing, issue #174). Optional: if either hook does not apply, the game draws it.
 */
@Mixin(Hud.class)
abstract class HudMixin {
    @Inject(method = "displayScoreboardSidebar", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$sidebar(GuiGraphicsExtractor graphics, Objective objective, CallbackInfo ci) {
        if (SidebarStyle.draw(graphics, objective)) {
            ci.cancel();
        }
    }

    /**
     * The action bar: on our backing in Inter (issue #174), else the game's drawing with its
     * colours through the server colour table.
     */
    @WrapOperation(method = "extractOverlayMessage", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;textWithBackdrop(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIII)V"),
            require = 0)
    private void sbu$actionBar(GuiGraphicsExtractor graphics, Font font, Component message, int x, int y, int width,
            int color, Operation<Void> original) {
        if (!ActionBarStyle.draw(graphics, message, color)) {
            original.call(graphics, font, StyledText.actionBar(message), x, y, width, color);
        }
    }
}