package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import io.github.maltenn.skyblockultimate.platform.chat.ChatSearch;
import io.github.maltenn.skyblockultimate.platform.ui.HudHost;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatSheet;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The open chat (issue #174): our sheet, tabs and input well replace the game's input fill, and a
 * left click on a tab selects it, and one on a HUD card with a click action runs it (round 5: the
 * price source of a profit; client-side only). A tab click never reaches the server unless the player turned
 * on Tab switches channel (then it sends that channel's {@code /chat} command). Optional: without
 * these hooks the game's open chat is unchanged.
 */
@Mixin(ChatScreen.class)
abstract class ChatScreenMixin {
    @Shadow
    protected EditBox input;

    @WrapWithCondition(method = "extractRenderState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"), require = 0)
    private boolean sbu$sheet(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int color) {
        ChatScreen screen = (ChatScreen) (Object) this;
        return !ChatSheet.draw(graphics, screen.width, screen.height);
    }

    /** Ctrl+F searches the chat. The text box has no use for it. */
    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$search(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (ChatSearch.key(event) && ChatSearch.open(input.getValue())) cir.setReturnValue(true);
    }

    @Inject(method = "mouseClicked", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/input/MouseButtonEvent;isLeftMouse()Z"), cancellable = true, require = 0)
    private void sbu$tab(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        if (event.isLeftMouse() && ChatSheet.searchHit(event.x(), event.y()) && ChatSearch.open(input.getValue())) {
            cir.setReturnValue(true);
            return;
        }
        if (event.isLeftMouse() && (ChatSheet.click(event.x(), event.y()) || HudHost.click(event.x(), event.y()))) {
            cir.setReturnValue(true);
        }
    }
}
