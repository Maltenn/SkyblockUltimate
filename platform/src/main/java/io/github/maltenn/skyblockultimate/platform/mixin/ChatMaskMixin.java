package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.capture.DisplayMaskHook;
import org.spongepowered.asm.mixin.Mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.maltenn.skyblockultimate.api.text.TextRewrites.Place;
import io.github.maltenn.skyblockultimate.platform.capture.TextRewriteHook;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChatComponent.class)
abstract class ChatMaskMixin implements DisplayMaskHook.Chat {
    @WrapOperation(method = "addMessageToDisplayQueue", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/chat/GuiMessage;splitLines(Lnet/minecraft/client/gui/Font;I)Ljava/util/List;"),
            require = 0)
    private List<GuiMessage.Line> sbu$displayCopy(GuiMessage message, Font font, int width,
            Operation<List<GuiMessage.Line>> split) {
        GuiMessage shown = DisplayMaskHook.display(message);
        var lines = split.call(shown, font, width);
        if (shown == message || !TextRewriteHook.enabled(Place.CHAT)) return lines;
        // Vanilla's line parent is the receiver of splitLines. Copy/search need the stored message.
        return lines.stream().map(row -> new GuiMessage.Line(message, row.content(), row.endOfEntry())).toList();
    }
}
