package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.chat.ChatSearchBar;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ctrl+F in the open chat. Optional: without a hook the chat is the game's own. */
@Mixin(ChatScreen.class)
abstract class ChatSearchMixin {
    @Shadow
    protected EditBox input;

    @Inject(method = "init()V", at = @At("RETURN"), require = 0)
    private void sbu$searchOpened(CallbackInfo ci) {
        ChatSearchBar.opened(input);
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$searchKey(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (ChatSearchBar.key(input, event)) cir.setReturnValue(true);
    }

    @Inject(method = "onEdited", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$searchTyped(String text, CallbackInfo ci) {
        if (ChatSearchBar.typed(text)) ci.cancel();
    }

    /** A second lock on the door: whatever reaches this while searching is not sent. */
    @Inject(method = "handleChatInput", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$searchNeverSends(String text, boolean remember, CallbackInfo ci) {
        if (ChatSearchBar.searching()) ci.cancel();
    }

    @Inject(method = "removed", at = @At("HEAD"), require = 0)
    private void sbu$searchClosed(CallbackInfo ci) {
        ChatSearchBar.closed();
    }

    @Inject(method = "extractRenderState", at = @At("RETURN"), require = 0)
    private void sbu$searchDrawn(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        ChatSearchBar.draw(graphics);
    }
}
