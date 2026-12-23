package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.maltenn.skyblockultimate.platform.chat.ChatMotionHook;
import net.minecraft.client.gui.ActiveTextCollector.Parameters;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = {"net.minecraft.client.gui.components.ChatComponent$DrawingBackgroundGraphicsAccess",
        "net.minecraft.client.gui.components.ChatComponent$DrawingFocusedGraphicsAccess"})
abstract class ChatLineMotionMixin {
    @ModifyExpressionValue(method = "handleMessage", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/ActiveTextCollector$Parameters;withOpacity(F)Lnet/minecraft/client/gui/ActiveTextCollector$Parameters;"), require = 0)
    private Parameters sbu$shiftLine(Parameters text) {
        return ChatMotionHook.draw(text);
    }
}
