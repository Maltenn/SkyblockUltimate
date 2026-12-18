package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.chat.ChatHistory;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatComponent.class)
abstract class ChatHistoryMixin {
    @ModifyConstant(method = "addMessageToQueue", constant = @Constant(intValue = 100), require = 0)
    private int sbu$messageLimit(int vanilla) {
        return ChatHistory.messageLimit(vanilla);
    }

    @ModifyConstant(method = "addMessageToDisplayQueue", constant = @Constant(intValue = 100), require = 0)
    private int sbu$lineLimit(int vanilla) {
        return ChatHistory.lineLimit(vanilla);
    }

    @Inject(method = "clearMessages", at = @At("HEAD"), require = 0)
    private void sbu$beforeClear(boolean clearHistory, CallbackInfo ci) {
        ChatHistory.beforeClear(this);
    }
}
