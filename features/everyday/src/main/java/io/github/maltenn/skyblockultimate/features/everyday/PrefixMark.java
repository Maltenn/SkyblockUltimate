package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.ChatFilter.*;
import java.util.List;
import java.util.Optional;

/** One channel mark, anchored to the original row. */
record PrefixMark(String mode, boolean party, boolean guild, boolean coop, boolean friend, boolean npc) {
    private enum Channel {
        PARTY("Party", "☻", 0x5555FF),
        GUILD("Guild", "⚑", 0x00AA00),
        OFFICER("Officer", "★", 0x00AAAA),
        FRIEND("Friend", "♥", 0x55FF55),
        COOP("Co-op", "⌂", 0x55FFFF),
        NPC("NPC", "»", 0xFFFF55);

        final int width;
        final List<Span> spans;
        final Optional<String> hover;

        Channel(String label, String glyph, int rgb) {
            width = label.equals("NPC") ? "[NPC] ".length() : label.length() + " > ".length();
            spans = List.of(new Span(glyph + " ", rgb, false));
            hover = Optional.of(label);
        }
    }

    private Channel match(String text, int start) {
        if (mode.equals("full") || start >= text.length()) return null;
        boolean icon = mode.equals("icon");
        Channel channel = switch (text.charAt(start)) {
            case 'P' -> party && text.startsWith("Party > ", start) ? Channel.PARTY : null;
            case 'G' -> guild && text.startsWith("Guild > ", start) ? Channel.GUILD : null;
            case 'O' -> guild && text.startsWith("Officer > ", start) ? Channel.OFFICER : null;
            case 'C' -> coop && text.startsWith("Co-op > ", start) ? Channel.COOP : null;
            case 'F' -> icon && friend && text.startsWith("Friend > ", start) ? Channel.FRIEND : null;
            case '[' -> icon && npc && text.startsWith("[NPC] ", start) ? Channel.NPC : null;
            default -> null;
        };
        if (channel == null) return null;
        var key = icon ? ChatFormatPatterns.PREFIX : ChatFormatPatterns.CHANNEL;
        int end = text.indexOf('\n', start);
        return key.compiled().matcher(text).region(start, end < 0 ? text.length() : end).matches() ? channel : null;
    }

    boolean changes(String text, int start) { return match(text, start) != null; }

    Decision decorate(String text, int start, Insert time) {
        Channel channel = match(text, start);
        if (channel == null) return time == null ? Decision.KEEP : Decision.insert(List.of(time));
        int end = start + channel.width;
        var layout = new java.util.ArrayList<Range>(3);
        if (start > 0) layout.add(Range.keep(0, start));
        List<Insert> inserts = time == null ? List.of() : List.of(time);
        if (mode.equals("short")) {
            layout.add(Range.keep(start, start + 1));
            end -= 3;
        } else if (mode.equals("icon")) {
            var icon = new Insert(start, channel.spans, channel.hover);
            inserts = time == null ? List.of(icon) : List.of(time, icon);
        }
        layout.add(Range.keep(end, text.length()));
        return new Decision(false, Optional.empty(), List.of(), Optional.empty(), inserts, layout);
    }
}
