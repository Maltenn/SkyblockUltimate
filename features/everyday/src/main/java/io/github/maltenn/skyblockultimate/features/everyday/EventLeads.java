package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The player's extra reminder times before events, as typed: {@code 30m 10m; dark auction 5m 2m}. Times without a name
 * are for every reminded event, a named event has its own instead. A name can be a part, such as {@code zoo}.
 */
final class EventLeads {
    private final List<Long> all = new ArrayList<>();
    private final Map<SkyblockEvent, List<Long>> own = new EnumMap<>(SkyblockEvent.class);
    /** What was announced last: the event's start and the shortest time dealt with. */
    record Told(Instant start, long lead) {}

    EventLeads(String text) {
        for (String entry : text.toLowerCase(Locale.ROOT).split(";")) {
            var name = new StringBuilder();
            var times = new ArrayList<Long>();
            for (String word : entry.strip().split("[\\s,:]+")) {
                var length = ReminderTime.length(word);
                if (length.isPresent()) times.add(length.get().toSeconds());
                else name.append(' ').append(word.replace("'", ""));
            }
            String wanted = name.toString().strip();
            if (wanted.isEmpty()) {
                all.addAll(times);
                continue;
            }
            for (SkyblockEvent event : SkyblockEvent.values()) {
                if (event.id().replace('_', ' ').contains(wanted)
                        || event.displayName().toLowerCase(Locale.ROOT).replace("'", "").contains(wanted)) {
                    own.computeIfAbsent(event, ignored -> new ArrayList<>()).addAll(times);
                }
            }
        }
        own.values().forEach(times -> times.sort(Comparator.reverseOrder()));
        all.sort(Comparator.reverseOrder());
    }

    /** The shortest time before the event that has been reached, or -1. */
    long reached(SkyblockEvent event, long left) {
        long reached = -1;
        for (long lead : own.getOrDefault(event, all)) if (left <= lead) reached = lead;
        return reached;
    }
}
