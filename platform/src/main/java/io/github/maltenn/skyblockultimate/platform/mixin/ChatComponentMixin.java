package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatBacking;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Frames one chat draw for {@link ChatBacking} (design-language.md 9.7) and tells it how wide each
 * visible line is. Optional: without it the backing is never collected and the game's own
 * per-line fills stay.
 */
@Mixin(ChatComponent.class)
abstract class ChatComponentMixin {
    private static final String DRAW = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;"
            + "IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V";

    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    @Final
    private List<GuiMessage.Line> trimmedMessages;

    @Shadow
    private int chatScrollbarPos;

    @Shadow
    public abstract int getLinesPerPage();

    @Inject(method = DRAW, at = @At("HEAD"), require = 0)
    private void sbu$beginChat(ChatComponent.ChatGraphicsAccess access, int screenHeight, int ticks,
            ChatComponent.DisplayMode mode, CallbackInfo ci) {
        if (!ChatBacking.wanted()) {
            ChatBacking.begin(new int[0], 0, 1);
            return;
        }
        int count = Math.max(0, Math.min(trimmedMessages.size() - chatScrollbarPos, getLinesPerPage()));
        int[] widths = new int[count];
        for (int i = 0; i < count; i++) {
            widths[i] = minecraft.font.width(trimmedMessages.get(i + chatScrollbarPos).content());
        }
        float scale = minecraft.options.chatScale().get().floatValue();
        int chatBottom = Mth.floor((screenHeight - 40) / scale);
        int entryHeight = (int) (9 * (minecraft.options.chatLineSpacing().get() + 1.0));
        ChatBacking.begin(widths, chatBottom, entryHeight);
    }

    @Inject(method = DRAW, at = @At("RETURN"), require = 0)
    private void sbu$endChat(CallbackInfo ci) {
        ChatBacking.end();
    }
}