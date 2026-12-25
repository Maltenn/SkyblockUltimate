package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.render.NameTagTextHook;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TabListStyle;
import io.github.maltenn.skyblockultimate.platform.capture.DisplayMaskHook;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks.Surface;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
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
abstract class PlayerTabOverlayMixin implements DisplayMaskHook.Tab {
    @Inject(method = "getNameForDisplay", at = @At("RETURN"), cancellable = true, require = 0)
    private void sbu$mask(CallbackInfoReturnable<Component> cir) {
        var original = cir.getReturnValue();
        var masked = DisplayMaskHook.apply(Surface.TAB_LIST, original);
        if (masked != original) cir.setReturnValue(masked);
        else if (!TabListStyle.drawing()) {
            // Our own list draws the mark itself.
            var marked = NameTagTextHook.tabRow(original);
            if (marked != original) cir.setReturnValue(marked);
        }
    }

    @Inject(method = "extractContents", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$contents(GuiGraphicsExtractor graphics, int screenWidth, Scoreboard scoreboard, Objective objective,
            CallbackInfo ci) {
        if (DisplayMaskHook.blocks().tabList() || TabListStyle.draw(graphics, (PlayerTabOverlay) (Object) this, screenWidth, objective != null)) {
            ci.cancel();
        }
    }
}