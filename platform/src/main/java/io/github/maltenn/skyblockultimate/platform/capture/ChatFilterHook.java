package io.github.maltenn.skyblockultimate.platform.capture;

import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.core.text.ChatFilterRegistry;
import io.github.maltenn.skyblockultimate.core.text.ChatInserts;
import java.util.ArrayList;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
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
    private String lastPlain;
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
            if (decision.decorates() || !decision.spans().isEmpty()) {
                try {
                    if (decision.decorates()) return decorate(message, lastPlain, decision);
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
                        LOG.error("Chat styling failed, using fallback", e);
                    }
                }
            }
            return decision.replacement().<Component>map(Component::literal).orElse(message);
        });
    }

    static Component decorate(Component message, String plain, ChatFilter.Decision decision) {
        var texts = new ArrayList<String>();
        var styles = new ArrayList<Style>();
        var legacy = message.<Boolean>visitUnbounded((style, text) -> {
            // With legacy codes rejected, segment offsets already match GameTexts plain text.
            if (text.indexOf('§') >= 0) return Optional.of(true);
            texts.add(text);
            styles.add(style);
            return Optional.empty();
        }, Style.EMPTY);
        if (legacy.isPresent() || !String.join("", texts).equals(plain)) return message;
        var pieces = ChatInserts.plan(texts, decision.inserts(), plain.length());
        if (pieces.isEmpty()) return message;
        var result = Component.empty();
        for (var piece : pieces) {
            switch (piece) {
                case ChatInserts.Slice(int index, int start, int end) ->
                        result.append(Component.literal(texts.get(index).substring(start, end)).setStyle(styles.get(index)));
                case ChatInserts.Addition(var insert) -> {
                    for (var span : insert.spans()) {
                        Style style = Style.EMPTY.withColor(span.rgb()).withBold(span.bold());
                        if (insert.hover().isPresent()) {
                            style = style.withHoverEvent(new HoverEvent.ShowText(Component.literal(insert.hover().get())));
                        }
                        result.append(Component.literal(span.text()).setStyle(style));
                    }
                }
            }
        }
        return result;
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
            lastPlain = GameTexts.of(message).plain();
            lastDecision = filter.decide(lastPlain, capture.gameHover());
        } catch (RuntimeException | LinkageError e) {
            if (!failed) {
                failed = true;
                LOG.error("Skyblock Ultimate chat filter failed; chat is shown unchanged", e);
            }
        }
        return lastDecision;
    }
}
