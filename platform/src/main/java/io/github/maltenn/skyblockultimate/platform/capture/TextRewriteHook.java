package io.github.maltenn.skyblockultimate.platform.capture;

import io.github.maltenn.skyblockultimate.api.text.ColorCodes.Span;
import io.github.maltenn.skyblockultimate.api.text.TextRewrites.Place;
import io.github.maltenn.skyblockultimate.core.text.TextRewriteStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/** Only called at display boundaries. Never cache a component carrying someone else's events. */
public final class TextRewriteHook {
    private static TextRewriteStore store;

    private TextRewriteHook() {}

    public static void install(TextRewriteStore service) {
        store = service;
        store.onRefresh(DisplayMaskHook::refreshChat);
    }

    public static boolean enabled(Place place) {
        return store != null && store.enabled(place);
    }

    public static Component draw(Place place, Component source) {
        if (source == null || !enabled(place)) return source;
        String plain = GameTexts.plain(source);
        var edits = store.edits(place, plain);
        if (edits.isEmpty()) return source;
        var texts = new ArrayList<String>();
        var styles = new ArrayList<Style>();
        var blocked = source.<Boolean>visitUnbounded((style, text) -> {
            if (place == Place.CHAT && style.getClickEvent() instanceof ClickEvent.RunCommand) {
                return Optional.of(true);
            }
            ChatFilterHook.splitLegacy(style, text, texts, styles);
            return Optional.empty();
        }, Style.EMPTY);
        if (blocked.isPresent() || !String.join("", texts).equals(plain)) return source;

        var output = Component.empty();
        int offset = 0;
        int resume = 0;
        int next = 0;
        for (int i = 0; i < texts.size(); i++) {
            int end = offset + texts.get(i).length();
            Style style = styles.get(i);
            int from = Math.max(offset, resume);
            while (next < edits.size() && edits.get(next).start() < end) {
                var edit = edits.get(next++);
                append(output, plain, from, edit.start(), style);
                replacement(output, edit.spans(), style);
                from = resume = edit.end();
            }
            append(output, plain, from, end, style);
            offset = end;
        }
        return output;
    }

    private static void append(MutableComponent out, String text, int start, int end, Style style) {
        if (start < end) out.append(Component.literal(text.substring(start, end)).setStyle(style));
    }

    private static void replacement(MutableComponent out, List<Span> spans, Style base) {
        for (Span span : spans) {
            Style style = base.withObfuscated(false);
            if (span.rgb() >= 0) style = style.withColor(span.rgb());
            if (span.bold()) style = style.withBold(true);
            if (span.italic()) style = style.withItalic(true);
            if (span.underline()) style = style.withUnderlined(true);
            if (span.strike()) style = style.withStrikethrough(true);
            out.append(Component.literal(span.text()).setStyle(style));
        }
    }

    /** Run before mod additions. Only original rows survive the lore editor by identity. */
    public static void tooltip(List<Component> lines, List<Component> originals, boolean serverMenu) {
        for (int i = serverMenu ? 1 : 0; i < lines.size(); i++) {
            Component line = lines.get(i);
            if (originals != null && originals.stream().noneMatch(row -> row == line)) continue;
            Component result = draw(Place.TOOLTIP, line);
            if (line != result) lines.set(i, result);
        }
    }
}
