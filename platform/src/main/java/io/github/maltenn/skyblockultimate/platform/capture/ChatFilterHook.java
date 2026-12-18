package io.github.maltenn.skyblockultimate.platform.capture;

import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.core.text.ChatFilterRegistry;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Applies the chat filter to game messages (not the action bar): a hidden line is not shown, a
 * replacement falls back to plain text. Registered after {@link GameCapture}, which records every
 * line in its own allow listener first, so hidden lines still reach features and rules. Any error
 * shows the line unchanged.
 */
public final class ChatFilterHook {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");

    private final ChatFilterRegistry filter;
    private final BooleanSupplier onSkyblock;
    private Component lastMessage;
    private ChatFilter.Decision lastDecision = ChatFilter.Decision.KEEP;
    private boolean failed;

    private final GameCapture capture;

    public ChatFilterHook(ChatFilterRegistry filter, BooleanSupplier onSkyblock, GameCapture capture) {
        this.capture = capture;
        this.filter = filter;
        this.onSkyblock = onSkyblock;
    }

    public void register() {
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> overlay || !decide(message).hide());
        ClientReceiveMessageEvents.MODIFY_GAME.register((message, overlay) -> {
            if (overlay) {
                return message;
            }
            ChatFilter.Decision decision = decide(message);
            if (!decision.spans().isEmpty()) {
                try {
                    var line = Component.empty();
                    for (var span : decision.spans()) {
                        line.append(Component.literal(span.text()).withStyle(style ->
                                style.withColor(span.rgb()).withBold(span.bold())));
                    }
                    decision.hover().ifPresent(text -> line.withStyle(style ->
                            style.withHoverEvent(new HoverEvent.ShowText(Component.literal(text)))));
                    return line;
                } catch (RuntimeException | LinkageError e) {
                    if (!failed) {
                        failed = true;
                        LOG.error("Chat styling failed, showing plain text", e);
                    }
                }
            }
            return decision.replacement().<Component>map(Component::literal).orElse(message);
        });
    }

    /** One decision per message: the allow and modify listeners ask for the same line in a row. */
    private ChatFilter.Decision decide(Component message) {
        if (message == lastMessage) {
            return lastDecision;
        }
        lastMessage = message;
        lastDecision = ChatFilter.Decision.KEEP;
        if (filter.isEmpty() || !onSkyblock.getAsBoolean()) {
            return lastDecision;
        }
        try {
            lastDecision = filter.decide(GameTexts.of(message).plain(), capture.gameHover());
        } catch (RuntimeException | LinkageError e) {
            if (!failed) {
                failed = true;
                LOG.error("Skyblock Ultimate chat filter failed; chat is shown unchanged", e);
            }
        }
        return lastDecision;
    }
}
