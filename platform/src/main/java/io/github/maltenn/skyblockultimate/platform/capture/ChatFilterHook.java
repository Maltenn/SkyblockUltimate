package io.github.maltenn.skyblockultimate.platform.capture;

import com.google.common.collect.MapMaker;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Effect;
import io.github.maltenn.skyblockultimate.core.text.ChatFilterRegistry;
import io.github.maltenn.skyblockultimate.core.text.ChatInserts;
import io.github.maltenn.skyblockultimate.core.text.ChatLayout;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.domain.chat.ChatClassifier;
import io.github.maltenn.skyblockultimate.domain.chat.ChatSearch;
import io.github.maltenn.skyblockultimate.platform.ui.UiFonts;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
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

    // A reordered sender may no longer match a server pattern. Keep provenance only for the
    // lifetime of that exact component. Repeat chips wrap it as their first child.
    private static final java.util.Map<Component, String> SOURCES = new MapMaker().weakKeys().makeMap();

    private static final java.util.Map<Component, Boolean> SUMMARIES = new MapMaker().weakKeys().makeMap();

    /** The server's own words for a line that this hook rearranged or marked, else {@code plain}. */
    public static String beforeLayout(Component message, String plain) {
        String source = SOURCES.get(message);
        if (source != null) return source;
        if (message.getSiblings().size() == 2) {
            Component first = message.getSiblings().getFirst();
            source = SOURCES.get(first);
            if (source != null) {
                String prefix = GameTexts.plain(first);
                if (plain.startsWith(prefix)) return source + plain.substring(prefix.length());
            }
        }
        return plain;
    }

    /** Earlier chat comes back from disk without its server text: tell it again. */
    public static void restored(Component message, String source) {
        if (!source.equals(message.getString())) SOURCES.put(message, source);
    }

    private static Component pending;
    private static ChatFilter.Decision block;

    /** Never buffer or cancel chat. Only collapse a complete block after vanilla added its last line. */
    public static void displayed(ChatStyle.View view) {
        if (pending == null) return;
        Component expected = pending;
        pending = null;
        var decision = block;
        block = null;
        try {
            var messages = view.sbu$messages();
            if (!messages.isEmpty() && messages.getFirst().content() == expected && compact(messages, decision))
                view.sbu$refresh();
        } catch (RuntimeException | LinkageError error) {
            LOG.warn("Could not compact chat block", error);
        }
    }

    static boolean compact(List<GuiMessage> messages, ChatFilter.Decision decision) {
        var lines = decision.block();
        boolean carry = decision.onHoverCompact().isPresent();
        if (lines.size() < 2 || lines.size() > (carry ? ChatFilter.Decision.MAX_HOVER_LINES : 8)) return false;
        // The filter for blank and separator lines may have hidden some of the block's own: they are only decoration.
        int[] rows = new int[lines.size()];
        int used = 0;
        for (int i = lines.size() - 1; i >= 0; i--) {
            Component text = used < messages.size() ? messages.get(used).content() : null;
            if (text != null && lines.get(i).equals(beforeLayout(text, GameTexts.plain(text)))) rows[i] = used++;
            else if (i < lines.size() - 1 && ChatClassifier.isSeparator(lines.get(i))) rows[i] = -1;
            else return false;
        }
        if (used < 2) return false;
        var original = Component.empty();
        for (int i = 0; i < lines.size(); i++) {
            if (rows[i] < 0) continue;
            var row = messages.get(rows[i]);
            Component text = row.content();
            if (row.signature() != null) return false;
            var details = new java.util.LinkedHashSet<Component>();
            if (text.<Boolean>visitUnbounded((style, part) -> {
                if (style.getClickEvent() != null) return Optional.of(true);
                if (style.getHoverEvent() == null) return Optional.empty();
                if (!carry || !(style.getHoverEvent() instanceof HoverEvent.ShowText show)) return Optional.of(true);
                details.add(show.value());
                return Optional.empty();
            }, Style.EMPTY).isPresent()) return false;
            if (!original.getSiblings().isEmpty()) original.append("\n");
            // A rolling summary already carries every original. Never include its obsolete label.
            if (carry && SUMMARIES.containsKey(text)) {
                if (details.size() != 1) return false;
                original.append(details.iterator().next());
                continue;
            }
            original.append(text);
            for (var detail : details) original.append("\n").append(detail);
        }
        var top = messages.getFirst();
        var summary = Component.literal(decision.replacement().orElseThrow())
                .withStyle(style -> style.withHoverEvent(new HoverEvent.ShowText(original)));
        var result = new GuiMessage(top.addedTime(), summary, null, top.source(), top.tag());
        if (carry) SUMMARIES.put(summary, true);
        messages.set(0, result);
        messages.subList(1, used).clear();
        decision.onHoverCompact().ifPresent(Runnable::run);
        return true;
    }

    /** How far back a block is looked for. */
    private static final int TAKE_BACK = 100;

    private static boolean takeBack(List<String> lines) {
        var gui = Minecraft.getInstance().gui;
        if (gui == null || gui.hud == null || !(gui.hud.getChat() instanceof ChatStyle.View view)) return false;
        try {
            if (!takeBack(view.sbu$messages(), lines)) return false;
            view.sbu$refresh();
            return true;
        } catch (RuntimeException | LinkageError error) {
            LOG.warn("Could not take a block out of the chat", error);
            return false;
        }
    }

    /** All of the block's lines or none. {@code messages} has the newest first, {@code lines} the oldest. */
    static boolean takeBack(List<GuiMessage> messages, List<String> lines) {
        int limit = Math.min(messages.size(), TAKE_BACK), next = 0, after = 0;
        var rows = new ArrayList<Integer>();
        for (int i = lines.size() - 1; i >= 0; i--) {
            String line = lines.get(i);
            if (line.isBlank()) {
                if (rows.isEmpty()) after++;
                else if (next < limit && is(messages.get(next), line)) rows.add(next++);
                continue;
            }
            int at = next;
            while (at < limit && !is(messages.get(at), line)) at++;
            if (at == limit) return false;
            // Blank lines below the last one go when they still stand right there.
            if (rows.isEmpty()) {
                for (int row = at - 1; row >= 0 && at - row <= after && messages.get(row).content().getString().isBlank(); row--) {
                    rows.addFirst(row);
                }
            }
            rows.add(at);
            next = at + 1;
        }
        if (rows.isEmpty()) return false;
        for (int row : rows.reversed()) messages.remove(row);
        return true;
    }

    private static boolean is(GuiMessage message, String line) {
        return message.signature() == null && line.equals(beforeLayout(message.content(), GameTexts.plain(message.content())));
    }

    private final ChatFolds folds = new ChatFolds();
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
        filter.onTakeBack(ChatFilterHook::takeBack);
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            if (overlay) return true;
            lastMessage = null;
            return !decide(message).hide();
        });
        ClientReceiveMessageEvents.MODIFY_GAME.register((message, overlay) -> {
            if (overlay) {
                return message;
            }
            ChatFilter.Decision decision = decide(message);
            if (!decision.block().isEmpty()) {
                pending = message;
                block = decision;
                return message;
            }
            if (folds.replacement != null) return folds.replacement;
            if (decision.decorates() || !decision.spans().isEmpty()) {
                try {
                    if (decision.decorates()) return arriving(message, lastPlain, decision);
                    return replaced(message, lastPlain, decision);
                } catch (RuntimeException | LinkageError e) {
                    if (!failed) {
                        failed = true;
                        LOG.error("Chat styling failed, using fallback", e);
                    }
                }
            }
            return decision.replacement().isPresent()
                    ? remember(Component.literal(decision.replacement().get()), lastPlain) : message;
        });
    }

    /** The chat tabs still go by the server's words: a Discord bridge line in our words stays guild chat. */
    public static Component replaced(Component message, String plain, ChatFilter.Decision decision) {
        return remember(styled(message, decision), plain);
    }

    private static Component remember(Component shown, String plain) {
        SOURCES.put(shown, plain);
        return shown;
    }

    /** A replacement in colour. A web address in it stays the link that the server made of it. */
    static Component styled(Component message, ChatFilter.Decision decision) {
        var line = Component.empty();
        var actions = actions(message);
        for (var span : decision.spans()) {
            var link = span.text().startsWith("http") ? link(message, span.text()) : null;
            Style own = Style.EMPTY.withColor(span.rgb()).withBold(span.bold());
            if (link != null) line.append(Component.literal(span.text()).setStyle(own.withClickEvent(link).withUnderlined(true)));
            else appendWithActions(line, span.text(), own, actions);
        }
        decision.hover().ifPresent(text -> line.withStyle(style ->
                style.withHoverEvent(new HoverEvent.ShowText(Component.literal(text)))));
        return line;
    }

    /** The words that do something when clicked, other than links, such as the CLICK of an auction line. */
    private static java.util.Map<String, ClickEvent> actions(Component message) {
        var found = new java.util.LinkedHashMap<String, ClickEvent>();
        message.visitUnbounded((style, run) -> {
            String words = run.replaceAll("§.", "").strip();
            if (words.length() > 1 && style.getClickEvent() != null
                    && !(style.getClickEvent() instanceof ClickEvent.OpenUrl)) found.putIfAbsent(words, style.getClickEvent());
            return Optional.empty();
        }, Style.EMPTY);
        return found;
    }

    /** Words the filter kept still do what the server made them do. */
    private static void appendWithActions(MutableComponent line, String text, Style style,
                                          java.util.Map<String, ClickEvent> actions) {
        for (var action : actions.entrySet()) {
            int at = text.indexOf(action.getKey());
            if (at < 0) continue;
            int end = at + action.getKey().length();
            if (at > 0) line.append(Component.literal(text.substring(0, at)).setStyle(style));
            line.append(Component.literal(action.getKey()).setStyle(style.withClickEvent(action.getValue())));
            if (end < text.length()) appendWithActions(line, text.substring(end), style, actions);
            return;
        }
        line.append(Component.literal(text).setStyle(style));
    }

    /** The original line's own link for exactly this text, or null: a filter cannot make up a target. */
    private static ClickEvent link(Component message, String text) {
        return message.<ClickEvent>visitUnbounded((style, run) ->
                style.getClickEvent() instanceof ClickEvent.OpenUrl url
                        && run.replaceAll("§.", "").strip().equals(text) ? Optional.of(url) : Optional.empty(),
                Style.EMPTY).orElse(null);
    }

    public static Component arriving(Component message, String plain, ChatFilter.Decision decision) {
        Component result = decorate(message, plain, decision);
        if (result != message) SOURCES.put(result, plain);
        return result;
    }

    static Component decorate(Component message, String plain, ChatFilter.Decision decision) {
        // Re-evaluate on each wrap, including old messages after a font change.
        return decorate(message, plain, decision, !decision.inline().isEmpty() && ChatStyle.smooth());
    }

    static Component decorate(Component message, String plain, ChatFilter.Decision decision, boolean smooth) {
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
        if (!decision.layout().isEmpty() || !decision.inline().isEmpty()) {
            var plan = ChatLayout.plan(texts, decision.layout(), decision.inserts(), plain.length());
            if (plan.isEmpty()) return message;
            Style[] original = new Style[plain.length()];
            int[] bases = new int[texts.size()];
            int offset = 0;
            for (int i = 0; i < texts.size(); i++) {
                bases[i] = offset;
                int end = offset + texts.get(i).length();
                java.util.Arrays.fill(original, offset, end, styles.get(i));
                offset = end;
            }
            var inline = decision.inline().isEmpty() ? null : new InlineRenderer(plain, original, decision.inline());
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
                        if (inline == null) {
                            line.append(Component.literal(texts.get(index).substring(start, end)).setStyle(style));
                        } else inline.append(line, bases[index] + start, bases[index] + end, style, smooth);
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

    /** Overlay only at draw time. The text here already includes any streamer masks. */
    private static final class InlineRenderer {
        private static final FontDescription UNICODE =
                new FontDescription.Resource(Identifier.withDefaultNamespace("uniform"));
        private final String plain;
        private final ChatLayout.Ink[] ink;
        private final java.util.Map<ChatFilter.Inline, HoverEvent> spoilers = new java.util.HashMap<>();

        InlineRenderer(String plain, Style[] original, List<ChatFilter.Inline> runs) {
            this.plain = plain;
            ink = ChatLayout.overlay(plain.length(), runs, i -> original[i].getClickEvent() != null,
                    i -> original[i].getClickEvent() instanceof ClickEvent.OpenUrl);
        }

        void append(MutableComponent line, int start, int end, Style base, boolean smooth) {
            while (start < end) {
                int from = start;
                var run = ink[start++];
                while (start < end && ink[start] == run) start++;
                var effects = run.effects();
                if (effects.contains(Effect.REMOVE)) continue;

                Style style = base;
                if (run.rgb() >= 0) style = style.withColor(run.rgb());
                if (effects.contains(Effect.BOLD)) style = style.withBold(true);
                if (effects.contains(Effect.ITALIC)) style = style.withItalic(true);
                if (effects.contains(Effect.STRIKE)) style = style.withStrikethrough(true);
                if (effects.contains(Effect.UNDERLINE)) style = style.withUnderlined(true);
                String text;
                if (run.spoiler() == null) {
                    text = plain.substring(from, start);
                } else {
                    text = "█".repeat(plain.codePointCount(from, start));
                    style = style.withHoverEvent(spoilers.computeIfAbsent(run.spoiler(), this::reveal));
                }
                if (smooth && effects.contains(Effect.BOLD) && FontDescription.DEFAULT.equals(style.getFont())) {
                    appendSmoothBold(line, text, style);
                } else {
                    line.append(Component.literal(text).setStyle(style));
                }
            }
        }

        // StyledText converts default-font bold to the same cut as plain chat. Explicit fonts
        // keep Minecraft's bold stroke and advance, including on the vanilla Unicode fallback.
        private static void appendSmoothBold(MutableComponent line, String text, Style style) {
            var medium = UiFonts.font(TextStyle.MEDIUM, UiFonts.guiScale());
            for (int start = 0; start < text.length();) {
                var font = boldFont(text.codePointAt(start), medium);
                int end = start;
                do {
                    end += Character.charCount(text.codePointAt(end));
                } while (end < text.length() && boldFont(text.codePointAt(end), medium).equals(font));
                line.append(Component.literal(text.substring(start, end)).setStyle(style.withFont(font)));
                start = end;
            }
        }

        // Hypixel's private-use icons are only in the default font (its resource pack). Unicode would draw boxes.
        private static FontDescription boldFont(int codePoint, FontDescription medium) {
            if (UiFonts.covers(codePoint)) return medium;
            return Character.getType(codePoint) == Character.PRIVATE_USE ? FontDescription.DEFAULT : UNICODE;
        }

        private HoverEvent reveal(ChatFilter.Inline run) {
            var text = new StringBuilder();
            for (int i = run.start(); i < run.end(); i++) {
                if (!ink[i].effects().contains(Effect.REMOVE)) text.append(plain.charAt(i));
            }
            return new HoverEvent.ShowText(Component.literal(text.toString()));
        }
    }

    /** The message with these parts of its plain text in one colour, underlined. The rest keeps its look. */
    public static Component mark(Component message, List<ChatSearch.Hit> hits, int rgb) {
        if (hits.isEmpty()) return message;
        var texts = new ArrayList<String>();
        var styles = new ArrayList<Style>();
        message.<Boolean>visitUnbounded((style, text) -> {
            splitLegacy(style, text, texts, styles);
            return Optional.empty();
        }, Style.EMPTY);
        var out = Component.empty();
        int from = 0;
        for (int i = 0; i < texts.size(); i++) {
            String text = texts.get(i);
            int at = 0;
            for (var hit : hits) {
                int start = Math.clamp(hit.from() - from, at, text.length()), end = Math.clamp(hit.to() - from, start, text.length());
                if (start == end) continue;
                if (start > at) out.append(Component.literal(text.substring(at, start)).setStyle(styles.get(i)));
                out.append(Component.literal(text.substring(start, end)).setStyle(styles.get(i).withColor(rgb).withUnderlined(true)));
                at = end;
            }
            if (at < text.length()) out.append(Component.literal(text.substring(at)).setStyle(styles.get(i)));
            from += text.length();
        }
        return out;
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
        folds.replacement = null;
        lastDecision = ChatFilter.Decision.KEEP;
        if (filter.isEmpty() || !onSkyblock.getAsBoolean()) {
            folds.clear();
            return lastDecision;
        }
        try {
            lastPlain = GameTexts.plain(message);
            folds.accept(filter, message, lastPlain);
            if (folds.hidden) return lastDecision = ChatFilter.Decision.HIDE;
            if (folds.replacement != null) return lastDecision;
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
