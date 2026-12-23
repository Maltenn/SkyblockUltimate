package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.chat.ChatMotionHook;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatComponent.class)
abstract class ChatMotionMixin {
    @Shadow @Final private List<GuiMessage> allMessages;
    @Shadow @Final private List<GuiMessage.Line> trimmedMessages;
    @Shadow @Final private Minecraft minecraft;
    @Shadow private int chatScrollbarPos;
    @Shadow private int getWidth() { throw new AssertionError("shadowed"); }
    @Shadow private double getScale() { throw new AssertionError("shadowed"); }
    @Shadow private int getLineHeight() { throw new AssertionError("shadowed"); }

    @Inject(method = "addMessage", at = @At("RETURN"), require = 0)
    private void sbu$added(CallbackInfo ci) {
        // Identity survives wrapping and the history cap. Hidden messages contribute no rows.
        int count = 0;
        while (count < 4 && count < trimmedMessages.size() && !allMessages.isEmpty()
                && trimmedMessages.get(count).parent() == allMessages.getFirst()) count++;
        ChatMotionHook.finishArrival(minecraft.gui.hud.getGuiTicks(), count, chatScrollbarPos);
    }

    @Inject(method = {"refreshTrimmedMessages", "clearMessages", "scrollChat"}, at = @At("HEAD"), require = 0)
    private void sbu$cancelGlide(CallbackInfo ci) {
        ChatMotionHook.reset();
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;"
            + "Lnet/minecraft/client/gui/Font;ILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V",
            at = @At("HEAD"), require = 0)
    private void sbu$frame(GuiGraphicsExtractor graphics, net.minecraft.client.gui.Font font, int ticks,
            ChatComponent.DisplayMode mode, boolean cursor, CallbackInfo ci) {
        float rows = ChatMotionHook.sample(chatScrollbarPos);
        if (rows == 0) return;
        // Queue and restriction prompts use the same text collector outside the rows.
        if ((mode != ChatComponent.DisplayMode.FOREGROUND && mode != ChatComponent.DisplayMode.BACKGROUND)
                || minecraft.gui.chatListener().queueSize() > 0) {
            ChatMotionHook.reset();
            return;
        }
        ChatMotionHook.frame(rows * getLineHeight(), graphics.guiWidth(), graphics.guiHeight(), (float) getScale(), getWidth());
    }
}
