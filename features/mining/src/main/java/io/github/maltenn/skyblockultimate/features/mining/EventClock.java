package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Which mining event runs and until when, from the chat and the tab list. Only arithmetic, so everyone who has to
 * know keeps one: the event's own rows, and Don Expresso and the Raffle, which another switch turns off. Seconds.
 */
final class EventClock {
    /**
     * Since patch 0.27.2 (2026-10-06) a Fiesta lasts the mayor's whole term, so it is no event to
     * watch: it only fires its trigger, and the event running beside it keeps its place.
     */
    private static final String FIESTA = "Mining Fiesta";

    /** How long each event runs. Source: SkyHanni MiningEventsApi.kt. */
    private static final Map<String, Long> MINUTES = Map.of("Goblin Raid", 5L, "Raffle", 3L, "Mithril Gourmand", 10L,
            "Better Together", 20L, "Gone With The Wind", 20L, "2x Powder", 15L);

    private String event;
    private String ended = "";
    /** The {@code Ends in} row the times come from. Other widgets refresh while it still says the same. */
    private String endsRow = "";
    private long startedAt;
    private long endsAt;
    private long endedAt;

    Optional<String> event() { return Optional.ofNullable(event); }

    long elapsed(long now) { return Math.max(0, now - startedAt); }

    long left(long now) { return event == null ? 0 : Math.max(0, endsAt - now); }

    /** Each of these returns whether the event or its times are news. */
    boolean started(String name, long now) {
        if (name.equals(FIESTA)) return false;
        run(name, now, now + MINUTES.getOrDefault(name, 20L) * 60);
        return true;
    }

    boolean ended(String name, long now) {
        if (!name.equals(event)) return false;
        forget(now);
        return true;
    }

    /** Without an end from the chat or the tab list the event's length decides. */
    boolean overdue(long now) {
        if (event == null || now <= endsAt + 10) return false;
        forget(now);
        return true;
    }

    /** Whether a widget names the event, a cheap look before the whole list is read. */
    static boolean names(TabWidget widget) {
        return names(widget.header()) || widget.lines().stream().anyMatch(EventClock::names);
    }

    private static boolean names(String row) {
        return GoblinPatterns.EVENT_WIDGET.compiled().matcher(row.strip()).matches();
    }

    /**
     * What the tab list says about the running event. Joining halfway is no news to alert about. The tab list
     * can lag behind the chat for a few seconds after a start or an end.
     */
    boolean read(TabList tab, long now) {
        if (event != null && now >= startedAt && now - startedAt < 5) return false;
        List<String> rows = tab.widgets().stream()
                .flatMap(widget -> Stream.concat(Stream.of(widget.header()), widget.lines().stream()))
                .map(String::strip).toList();
        for (int i = 0; i < rows.size(); i++) {
            if (GoblinPatterns.EVENT_NONE.compiled().matcher(rows.get(i)).matches()) {
                return event != null && ended(event, now);
            }
            var running = GoblinPatterns.EVENT_WIDGET.compiled().matcher(rows.get(i));
            if (!running.matches()) continue;
            String name = MiningTab.titleCase(running.group("event").strip().toUpperCase(Locale.ROOT));
            if (name.equals(FIESTA)) continue;
            long seconds = 0;
            String row = "";
            for (int j = i + 1; j < Math.min(rows.size(), i + 3) && seconds == 0; j++) {
                var end = GoblinPatterns.EVENT_ENDS.compiled().matcher(rows.get(j));
                if (!end.matches()) continue;
                row = rows.get(j);
                seconds = MiningTab.seconds(end.group("duration")).orElse(0);
            }
            boolean same = name.equals(event);
            if (same && row.equals(endsRow)) return false;
            boolean changed = event != null && !same && ended(event, now);
            boolean late = name.equals(ended) && now - endedAt < 10;
            if (seconds > 0 && MINUTES.containsKey(name) && (same || !late)) {
                run(name, now + seconds - MINUTES.get(name) * 60, now + seconds);
                endsRow = row;
                return true;
            }
            return changed;
        }
        return false;
    }

    private void run(String name, long start, long end) {
        event = name;
        endsRow = "";
        startedAt = start;
        endsAt = end;
    }

    private void forget(long now) {
        ended = event;
        endedAt = now;
        event = null;
    }
}
