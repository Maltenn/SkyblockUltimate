package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.ChatDisplay.Line;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Insert;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Span;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Cache the visible minute separately from the full-resolution hover. */
final class ChatTime {
    private static final DateTimeFormatter HOVER = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm:ss", Locale.ENGLISH);
    private final DateTimeFormatter format;
    private final ZoneId zone;
    private final int period;
    private long bucket = Long.MIN_VALUE;
    private long second = Long.MIN_VALUE;
    private List<Span> spans;
    private Optional<String> hover;

    ChatTime(String mode, ZoneId zone) {
        this.zone = zone;
        period = mode.endsWith("_seconds") ? 1000 : 60000;
        format = DateTimeFormatter.ofPattern(switch (mode) {
            case "24h" -> "HH:mm";
            case "24h_seconds" -> "HH:mm:ss";
            case "12h" -> "h:mm a";
            case "12h_seconds" -> "h:mm:ss a";
            default -> throw new IllegalArgumentException(mode);
        }, Locale.ENGLISH);
    }

    Insert mark(Line line) {
        if (line.text().startsWith("    ", line.start())) return null;
        long millis = line.shownAtMillis();
        long seconds = Math.floorDiv(millis, 1000);
        if (second != seconds) {
            var local = Instant.ofEpochMilli(millis).atZone(zone);
            long current = Math.floorDiv(millis, period);
            if (bucket != current) {
                spans = List.of(new Span(format.format(local) + " ", 0x808080, false));
                bucket = current;
            }
            hover = Optional.of(HOVER.format(local));
            second = seconds;
        }
        return new Insert(line.start(), spans, hover);
    }
}
