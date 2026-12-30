package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/** On which day each item with an id of its own was last held or worn, and on how many days somebody watched. Per profile. */
final class CleanDays {
    private static final String USED = "used", DAYS = "days";
    private static final int MOST = 400;

    private final Tracker tracker;
    /** Oldest first. */
    private final Map<String, Long> used = new LinkedHashMap<>();
    private long played, last = -1;

    CleanDays(Tracker tracker) {
        this.tracker = tracker;
        read(tracker.label(USED).orElse(""), (print, day) -> used.put(print, day));
        read(tracker.label(DAYS).orElse(""), (count, day) -> {
            played = number(count);
            last = day;
        });
    }

    private static void read(String text, java.util.function.BiConsumer<String, Long> to) {
        for (String part : text.split(";")) {
            int at = part.indexOf('=');
            if (at > 0 && number(part.substring(at + 1)) >= 0) to.accept(part.substring(0, at), number(part.substring(at + 1)));
        }
    }

    private static long number(String text) {
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException broken) {
            return -1;
        }
    }

    int played() { return (int) Math.max(0, played); }

    /** Days since its last use, empty when nobody saw one. */
    Optional<Long> since(String print, long today) {
        return Optional.ofNullable(used.get(print)).map(day -> Math.max(0, today - day));
    }

    /** Notes what is in use now. Saves at most once a day for each item. */
    void note(long today, Consumer<Consumer<String>> inUse) {
        if (today != last) {
            played = Math.max(0, played) + 1;
            last = today;
            tracker.setLabel(DAYS, played + "=" + last);
        }
        boolean[] changed = {false};
        inUse.accept(print -> {
            if (Long.valueOf(today).equals(used.get(print))) return;
            used.remove(print);
            used.put(print, today);
            changed[0] = true;
        });
        if (!changed[0]) return;
        while (used.size() > MOST) used.remove(used.keySet().iterator().next());
        tracker.setLabel(USED, used.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue()).collect(Collectors.joining(";")));
    }
}
