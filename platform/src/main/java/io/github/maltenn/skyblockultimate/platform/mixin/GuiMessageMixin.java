package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import java.util.List;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A chat message's wrapped lines (issue #174): wrapped in Space Grotesk, so the stored lines, their
 * widths and the click targets all use the font they are drawn in, and without separator lines.
 * Optional: without it the game's lines are used as they are.
 */
@Mixin(GuiMessage.class)
abstract class GuiMessageMixin {
    @ModifyArg(method = "splitLines", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/ComponentRenderUtils;wrapComponents("
                    + "Lnet/minecraft/network/chat/FormattedText;ILnet/minecraft/client/gui/Font;)Ljava/util/List;"),
            index = 0, require = 0)
    private FormattedText sbu$smooth(FormattedText content) {
        return content instanceof net.minecraft.network.chat.Component component ? ChatStyle.lineText(component) : content;
    }

    @Inject(method = "splitLines", at = @At("RETURN"), cancellable = true, require = 0)
    private void sbu$lines(CallbackInfoReturnable<List<FormattedCharSequence>> cir) {
        List<FormattedCharSequence> lines = cir.getReturnValue();
        List<FormattedCharSequence> kept = ChatStyle.lines(lines);
        if (kept != lines) {
            cir.setReturnValue(kept);
        }
    }
}
