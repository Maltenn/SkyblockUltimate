package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Span;
import io.github.maltenn.skyblockultimate.features.everyday.BridgeRewrite.Bridged;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Colours a bridge line like guild chat, with Discord and its author set apart. The text stays the same. */
final class BridgeLook {
    static final int GUILD = 0x00AA00, OFFICER = 0x00AAAA, DISCORD = 0x7F8CFF, QUIET = 0xAAAAAA, TEXT = 0xFFFFFF,
            LINK = 0x55FFFF, NAME = 0x55FFFF;
    /** Chat colours that read well on the dark chat box and are neither the prefix's nor plain text. */
    static final int[] NAMES = {0xFF7A7A, 0xFFB454, 0xFFE066, 0x9BE564, 0x5FE0B7, 0x55FFFF, 0x7CB8FF, 0xC9A0FF,
            0xFF8FD8, 0xE0C097};

    private BridgeLook() {}

    static List<Span> spans(Bridged line, boolean ownColours) {
        String text = line.text();
        int message = text.length() - line.message().length();
        int author = line.nameAt() + line.name().length();
        var spans = new ArrayList<Span>();
        add(spans, text.substring(0, line.labelAt()), line.channel().equals("officer") ? OFFICER : GUILD);
        add(spans, line.label(), DISCORD);
        add(spans, text.substring(line.labelAt() + line.label().length(), line.nameAt()), QUIET);
        add(spans, text.substring(line.nameAt(), author), ownColours ? colour(line.name()) : NAME);
        add(spans, text.substring(author, message), QUIET);
        int at = 0;
        var links = BridgePatterns.LINK.compiled().matcher(line.message());
        while (links.find()) {
            add(spans, line.message().substring(at, links.start()), TEXT);
            add(spans, links.group(), LINK);
            at = links.end();
        }
        add(spans, line.message().substring(at), TEXT);
        return List.copyOf(spans);
    }

    /** The same author always has the same colour, in every session. */
    static int colour(String name) {
        int hash = name.toLowerCase(Locale.ROOT).hashCode();
        return NAMES[Math.floorMod(hash ^ hash >>> 16, NAMES.length)];
    }

    private static void add(List<Span> spans, String text, int rgb) {
        if (!text.isEmpty()) spans.add(new Span(text, rgb, false));
    }
}
