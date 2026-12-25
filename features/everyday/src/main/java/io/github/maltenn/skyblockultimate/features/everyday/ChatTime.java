package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.ChatDisplay.Line;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Insert;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Span;
import io.github.maltenn.skyblockultimate.api.time.ClockFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/** Cache the visible minute separately from the full-resolution hover. */
final class ChatTime {
    private final DateTimeFormatter format, whole;
    private final ZoneId zone;
    private final int period;
    private long bucket = Long.MIN_VALUE;
    private long second = Long.MIN_VALUE;
    private List<Span> spans;
    private Optional<String> hover;

    ChatTime(String mode, ZoneId zone) {
        this.zone = zone;
        period = mode.endsWith("_seconds") ? 1000 : 60000;
        String style = mode.startsWith("12h") ? "12h" : "24h";
        format = ClockFormat.of(period == 1000 ? "HH:mm:ss" : "HH:mm", style);
        whole = ClockFormat.of("d MMM yyyy, HH:mm:ss", style);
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
            hover = Optional.of(whole.format(local));
            second = seconds;
        }
        return new Insert(line.start(), spans, hover);
    }
}
