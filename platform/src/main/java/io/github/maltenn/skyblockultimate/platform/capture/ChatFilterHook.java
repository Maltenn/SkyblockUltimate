package io.github.maltenn.skyblockultimate.platform.capture;

import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.core.text.ChatFilterRegistry;
import io.github.maltenn.skyblockultimate.core.text.ChatInserts;
import io.github.maltenn.skyblockultimate.core.text.ChatLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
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
                    return styled(message, decision);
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

    /** A replacement in colour. A web address in it stays the link that the server made of it. */
    static Component styled(Component message, ChatFilter.Decision decision) {
        var line = Component.empty();
        for (var span : decision.spans()) {
            var link = span.text().startsWith("http") ? link(message, span.text()) : null;
            line.append(Component.literal(span.text()).withStyle(style -> {
                Style own = style.withColor(span.rgb()).withBold(span.bold());
                return link == null ? own : own.withClickEvent(link).withUnderlined(true);
            }));
        }
        decision.hover().ifPresent(text -> line.withStyle(style ->
                style.withHoverEvent(new HoverEvent.ShowText(Component.literal(text)))));
        return line;
    }

    /** The original line's own link for exactly this text, or null: a filter cannot make up a target. */
    private static ClickEvent link(Component message, String text) {
        return message.<ClickEvent>visitUnbounded((style, run) ->
                style.getClickEvent() instanceof ClickEvent.OpenUrl url
                        && run.replaceAll("§.", "").strip().equals(text) ? Optional.of(url) : Optional.empty(),
                Style.EMPTY).orElse(null);
    }

    static Component decorate(Component message, String plain, ChatFilter.Decision decision) {
        var texts = new ArrayList<String>();
        var styles = new ArrayList<Style>();
        // Hypixel puts legacy codes inside literal text (live action bar and sidebar recordings,
        // 2026-12-14). Each code becomes a style here, as the game's font renderer reads it, so
        // segment offsets match GameTexts plain text (which drops every "§x") and the rebuilt
        // line draws the same.
        message.<Boolean>visitUnbounded((style, text) -> {
            splitLegacy(style, text, texts, styles);
            return Optional.empty();
        }, Style.EMPTY);
        if (!String.join("", texts).equals(plain)) return message;
        if (!decision.layout().isEmpty()) {
            var plan = ChatLayout.plan(texts, decision.layout(), decision.inserts(), plain.length());
            if (plan.isEmpty()) return message;
            Style[] original = new Style[plain.length()];
            int offset = 0;
            for (int i = 0; i < texts.size(); i++) {
                int end = offset + texts.get(i).length();
                java.util.Arrays.fill(original, offset, end, styles.get(i));
                offset = end;
            }
            var line = Component.empty();
            for (var piece : plan) {
                switch (piece) {
                    case ChatLayout.Text(String before, int at) ->
                            line.append(Component.literal(before).setStyle(original[at]));
                    case ChatLayout.Slice(int index, int start, int end, int rgb, int colourOf) -> {
                        Style style = styles.get(index);
                        var colour = colourOf < 0 ? null : original[colourOf].getColor();
                        if (colour != null) style = style.withColor(colour);
                        else if (rgb >= 0) style = style.withColor(rgb);
                        line.append(Component.literal(texts.get(index).substring(start, end)).setStyle(style));
                    }
                    case ChatLayout.Addition(var insert) -> {
                        for (var span : insert.spans()) {
                            Style style = Style.EMPTY.withColor(span.rgb()).withBold(span.bold());
                            if (insert.hover().isPresent()) {
                                style = style.withHoverEvent(new HoverEvent.ShowText(Component.literal(insert.hover().get())));
                            }
                            line.append(Component.literal(span.text()).setStyle(style));
                        }
                    }
                }
            }
            return line;
        }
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

    /**
     * Splits one styled run at its legacy codes: a colour code replaces the colour and clears
     * bold, italic and the rest, {@code §r} goes back to the run's own style, an unknown code is
     * dropped (GameTexts drops it too). Click and hover events stay on every piece.
     */
    static void splitLegacy(Style base, String text, List<String> texts, List<Style> styles) {
        Style current = base;
        StringBuilder piece = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c != '§' || i + 1 >= text.length()) {
                piece.append(c);
                continue;
            }
            ChatFormatting format = ChatFormatting.getByCode(text.charAt(++i));
            Style next = format == null ? current
                    : format == ChatFormatting.RESET ? base : current.applyLegacyFormat(format);
            if (!next.equals(current) && !piece.isEmpty()) {
                texts.add(piece.toString());
                styles.add(current);
                piece.setLength(0);
            }
            current = next;
        }
        if (!piece.isEmpty()) {
            texts.add(piece.toString());
            styles.add(current);
        }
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
            lastPlain = GameTexts.plain(message);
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
