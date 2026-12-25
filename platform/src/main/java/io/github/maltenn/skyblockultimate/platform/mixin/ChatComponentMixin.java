package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.maltenn.skyblockultimate.platform.chat.ChatPeekHook;
import io.github.maltenn.skyblockultimate.platform.chat.ChatMotionHook;
import io.github.maltenn.skyblockultimate.platform.chat.ChatHistory;
import io.github.maltenn.skyblockultimate.platform.chat.ChatScroll;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatBacking;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The chat component's hooks: frames one chat draw for {@link ChatBacking} (design-language.md
 * 9.7), and the calm chat of {@link ChatStyle} (issue #174): which messages are laid out (tabs
 * and folds; the history itself is untouched), merged repeats, and the roomier line spacing, read
 * the same way by drawing, scrolling and clicking. Every injector is optional: without one, that
 * part of the game's chat simply runs unchanged.
 */
@Mixin(ChatComponent.class)
abstract class ChatComponentMixin implements ChatStyle.View, ChatPeekHook.ChatApplied {
    private static final String DRAW = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;"
            + "IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V";
    private static final String ADD = "addMessage(Lnet/minecraft/network/chat/Component;"
            + "Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;"
            + "Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V";

    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    @Final
    private List<GuiMessage.Line> trimmedMessages;

    @Shadow
    @Final
    private List<GuiMessage> allMessages;

    @Shadow
    private int chatScrollbarPos;

    @Override
    public int sbu$peekScroll() {
        return chatScrollbarPos;
    }

    // Only the private draw sees foreground opacity. Keep the background graphics (no hover).
    @ModifyVariable(method = DRAW, at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private ChatComponent.DisplayMode sbu$peekMode(ChatComponent.DisplayMode mode) {
        return ChatPeekHook.draw() && mode == ChatComponent.DisplayMode.BACKGROUND
                ? ChatComponent.DisplayMode.FOREGROUND : mode;
    }

    @ModifyExpressionValue(method = "addMessageToDisplayQueue", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/ChatComponent;isChatFocused()Z"), require = 0)
    private boolean sbu$keepPeekPosition(boolean focused) {
        return ChatPeekHook.open() || focused;
    }

    @Shadow
    public abstract int getLinesPerPage();

    @Shadow
    public abstract boolean isChatFocused();

    @Shadow
    private int getLineHeight() {
        throw new AssertionError("shadowed");
    }

    @Shadow
    private void refreshTrimmedMessages() {
        throw new AssertionError("shadowed");
    }

    @Override
    public List<GuiMessage> sbu$messages() {
        return allMessages;
    }

    @Override
    public void sbu$refresh() {
        int scroll = chatScrollbarPos;
        var before = scroll > 0 ? List.copyOf(trimmedMessages) : List.<GuiMessage.Line>of();
        // In an open chat that is scrolled up the game moves on by one for every line it lays out, up to the oldest.
        chatScrollbarPos = 0;
        refreshTrimmedMessages();
        chatScrollbarPos = Math.max(0, Math.min(ChatScroll.restore(before, scroll, trimmedMessages),
                trimmedMessages.size() - getLinesPerPage()));
    }

    @Override
    public List<GuiMessage.Line> sbu$lines() {
        return trimmedMessages;
    }

    @Override
    public void sbu$show(GuiMessage message) {
        int first = -1;
        int last = -1;
        for (int i = 0; i < trimmedMessages.size(); i++) {
            if (trimmedMessages.get(i).parent() != message) continue;
            if (first < 0) first = i;
            last = i;
        }
        if (first < 0) return;
        int page = getLinesPerPage();
        chatScrollbarPos = Math.max(0, Math.min((first + last) / 2 - page / 2, trimmedMessages.size() - page));
    }

    @Override
    public int sbu$visibleLines() {
        return Math.max(0, Math.min(trimmedMessages.size() - chatScrollbarPos, getLinesPerPage()));
    }

    @Inject(method = DRAW, at = @At("HEAD"), require = 0)
    private void sbu$beginChat(ChatComponent.ChatGraphicsAccess access, int screenHeight, int ticks,
            ChatComponent.DisplayMode mode, CallbackInfo ci) {
        float opacity = minecraft.options.textBackgroundOpacity().get().floatValue();
        if (!ChatBacking.wanted()) {
            ChatBacking.begin(() -> 0, i -> 0, 0, 1, opacity);
            return;
        }
        float scale = (float) ChatStyle.scale(minecraft.options.chatScale().get());
        int chatBottom = Mth.floor((screenHeight - 40) / scale);
        int entryHeight = (int) (9 * (ChatStyle.spacing(minecraft.options.chatLineSpacing().get()) + 1.0));
        ChatBacking.begin(this::sbu$visibleLines,
                i -> minecraft.font.width(trimmedMessages.get(i + chatScrollbarPos).content()), chatBottom, entryHeight, opacity);
    }

    @Inject(method = DRAW, at = @At("RETURN"), require = 0)
    private void sbu$endChat(CallbackInfo ci) {
        ChatBacking.end();
    }

    /** The line spacing the draw uses (the only double local of the draw method). */
    @ModifyVariable(method = DRAW, at = @At("STORE"), ordinal = 0, require = 0)
    private double sbu$spacing(double spacing) {
        return ChatStyle.spacing(spacing);
    }

    /** The open chat ends at about the crosshair by default (round 9). */
    @Inject(method = "getHeight()I", at = @At("RETURN"), cancellable = true, require = 0)
    private void sbu$height(CallbackInfoReturnable<Integer> cir) {
        if (ChatPeekHook.height()) {
            try {
                cir.setReturnValue(ChatStyle.openHeight(ChatComponent.getHeight(minecraft.options.chatHeightFocused().get())));
                return;
            } catch (RuntimeException | LinkageError | AssertionError error) {
                ChatPeekHook.fail(error);
            }
        }
        cir.setReturnValue(isChatFocused() ? ChatStyle.openHeight(cir.getReturnValue())
                : ChatStyle.closedHeight(cir.getReturnValue(), getLineHeight()));
    }

    @Inject(method = "getWidth()I", at = @At("RETURN"), cancellable = true, require = 0)
    private void sbu$width(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(ChatStyle.width(cir.getReturnValue()));
    }

    @Inject(method = "getScale()D", at = @At("RETURN"), cancellable = true, require = 0)
    private void sbu$scale(CallbackInfoReturnable<Double> cir) {
        cir.setReturnValue(ChatStyle.scale(cir.getReturnValue()));
    }

    /** Page size and scrolling use the same spacing as the draw. */
    @Inject(method = "getLineHeight", at = @At("RETURN"), cancellable = true, require = 0)
    private void sbu$lineHeight(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue((int) (9.0 * (ChatStyle.spacing(minecraft.options.chatLineSpacing().get()) + 1.0)));
    }

    @Inject(method = ADD, at = @At("RETURN"), require = 0)
    private void sbu$compact(CallbackInfo ci) {
        io.github.maltenn.skyblockultimate.platform.capture.ChatFilterHook.displayed(this);
    }

    @ModifyVariable(method = ADD, at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private Component sbu$arrived(Component content) {
        ChatMotionHook.beginArrival();
        return ChatStyle.arrived(content, this, minecraft.gui.hud.getGuiTicks());
    }

    @Inject(method = "addMessageToDisplayQueue", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$shown(GuiMessage message, CallbackInfo ci) {
        ChatHistory.arriving(message);
        if (!ChatStyle.shows(message)) {
            ci.cancel();
        }
    }
}
