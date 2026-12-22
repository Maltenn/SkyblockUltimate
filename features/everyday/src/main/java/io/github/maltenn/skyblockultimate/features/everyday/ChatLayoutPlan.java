package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.ChatParts.Kind.*;

import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Range;
import io.github.maltenn.skyblockultimate.features.everyday.ChatParts.Kind;
import io.github.maltenn.skyblockultimate.features.everyday.ChatParts.Part;
import io.github.maltenn.skyblockultimate.features.everyday.ChatParts.Parts;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

final class ChatLayoutPlan {
    private ChatLayoutPlan() {}

    static final List<Kind> DEFAULT = List.of(LEVEL, EMBLEM, ISLAND, RANK, NAME, BADGE, GUILD_RANK);

    record Style(List<Kind> order, boolean brackets, String prefix, String colour, boolean keepYoutube) {
        boolean identity() {
            return order.equals(DEFAULT) && brackets && prefix.equals("full") && colour.equals("hypixel");
        }
    }

    static List<Kind> order(String input) {
        List<Kind> kinds = new ArrayList<>();
        for (String word : input.split(",")) {
            String key = word.strip().toUpperCase(Locale.ROOT);
            for (Kind kind : DEFAULT) {
                if (kind.name().equals(key) && !kinds.contains(kind)) kinds.add(kind);
            }
        }
        if (!kinds.contains(NAME)) kinds.add(NAME);
        return List.copyOf(kinds);
    }

    static Optional<List<Range>> plan(Parts parts, Style style) {
        if (style.identity()) return Optional.empty();
        List<Range> ranges = new ArrayList<>();
        Part channel = parts.find(CHANNEL);
        if (channel != null && !style.prefix.equals("hidden")) {
            if (style.prefix.equals("short")) {
                ranges.add(Range.keep(0, 1));
                ranges.add(Range.keep(channel.end() - 2, channel.end()));
            } else keep(ranges, channel);
        }
        Part direction = parts.find(DIRECTION);
        if (direction != null) keep(ranges, direction);
        boolean protectedRank = !style.order.contains(RANK) && (parts.staff() || parts.youtube() && style.keepYoutube);
        for (Kind kind : style.order) {
            if (kind == ISLAND) {
                for (Part part : parts.tokens()) {
                    if (part.kind() == ISLAND || part.kind() == GUEST) keep(ranges, part);
                }
                continue;
            }
            Part part = parts.find(kind);
            if (part == null) continue;
            if (kind == NAME) {
                if (protectedRank) keep(ranges, parts.find(RANK));
                int rgb = switch (style.colour) {
                    case "white" -> 0xFFFFFF;
                    case "gray" -> 0xAAAAAA;
                    default -> -1;
                };
                Part digits = style.colour.equals("level") ? parts.digits() : null;
                ranges.add(new Range(part.start(), part.end(), ranges.isEmpty() ? "" : " ",
                        rgb, digits == null ? -1 : digits.start()));
            } else keep(ranges, kind == LEVEL && !style.brackets ? parts.digits() : part);
        }
        for (Kind kind : List.of(SEPARATOR, MESSAGE)) {
            Part part = parts.find(kind);
            ranges.add(Range.keep(part.start(), part.end()));
        }

        // Compare source offsets, including the spaces replaced by joins, without building a string.
        int cursor = 0;
        for (Range range : ranges) {
            if (range.start() != cursor + range.before().length() || range.rgb() >= 0 || range.colourOf() >= 0
                    || !parts.line().startsWith(range.before(), cursor)) return Optional.of(ranges);
            cursor = range.end();
        }
        return Optional.empty();
    }

    private static void keep(List<Range> ranges, Part part) {
        ranges.add(Range.keep(part.start(), part.end(), ranges.isEmpty() ? "" : " "));
    }
}
