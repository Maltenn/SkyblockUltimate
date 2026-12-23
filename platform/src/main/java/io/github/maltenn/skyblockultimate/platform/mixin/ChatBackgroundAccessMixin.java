package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatBacking;
import io.github.maltenn.skyblockultimate.platform.chat.ChatMotionHook;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The closed chat's drawing: per-line fills become our one backing; line colours go through the table. */
@Mixin(targets = "net.minecraft.client.gui.components.ChatComponent$DrawingBackgroundGraphicsAccess")
abstract class ChatBackgroundAccessMixin {
    @Shadow
    @Final
    private GuiGraphicsExtractor graphics;

    @Inject(method = "fill", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$fill(int x0, int y0, int x1, int y1, int color, CallbackInfo ci) {
        if (ChatBacking.fill(graphics, x0, y0, x1, y1, color)) {
            ci.cancel();
        }
    }

    @Inject(method = "handleTag", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$tag(int x0, int y0, int x1, int y1, float opacity, GuiMessageTag tag, CallbackInfo ci) {
        if (ChatBacking.hideTag(tag)) {
            ci.cancel();
        }
    }

    @Inject(method = "handleMessage", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/ActiveTextCollector$Parameters;withOpacity(F)Lnet/minecraft/client/gui/ActiveTextCollector$Parameters;"), require = 0)
    private void sbu$line(int textTop, float opacity, FormattedCharSequence message,
            CallbackInfoReturnable<Boolean> cir) {
        ChatMotionHook.decorations(graphics, textTop, opacity, message);
    }

    @ModifyVariable(method = "handleMessage", at = @At("HEAD"), argsOnly = true, require = 0)
    private FormattedCharSequence sbu$message(FormattedCharSequence message) {
        return ChatBacking.text(message);
    }
}
