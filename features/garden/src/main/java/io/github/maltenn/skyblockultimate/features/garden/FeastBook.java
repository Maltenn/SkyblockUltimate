package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;

/** Both pages use epoch seconds. A read of one must not extend the lifetime of the other. */
final class FeastBook {
    private static final long MAX_AGE = 14 * 86400L;
    private List<String> current = List.of();
    private Map<String, OptionalLong> nextSeason = Map.of();
    private long mainAt;
    private long allAt;

    void readMain(List<String> crops, long now) {
        if (crops.size() != 4) return;
        if ((!current.isEmpty() && !current.containsAll(crops)) || stale(allAt, now)
                || endsAt().orElse(Long.MAX_VALUE) <= now) {
            nextSeason = Map.of();
            allAt = 0;
        }
        current = List.copyOf(crops);
        mainAt = now;
    }

    void readAll(Map<String, OptionalLong> delays, long now) {
        if (delays.isEmpty()) return;
        // Replacing the schedule also replaces the evidence that the old four expired.
        if (outdated(now)) {
            current = List.of();
            mainAt = 0;
        }
        Map<String, OptionalLong> times = new HashMap<>();
        delays.forEach((crop, delay) -> {
            if (delay.isEmpty()) {
                times.put(crop, OptionalLong.empty());
                return;
            }
            long time = snap(Math.round((now + delay.getAsLong()) / 60.0) * 60, delay.getAsLong());
            long prior = nextSeason.getOrDefault(crop, OptionalLong.empty()).orElse(time);
            times.put(crop, OptionalLong.of(prior > now && Math.abs(prior - time) <= 60 ? prior : time));
        });
        nextSeason = Map.copyOf(times);
        allAt = now;
    }

    void restore(List<String> crops, long main, Map<String, OptionalLong> times, long all) {
        current = List.copyOf(crops);
        mainAt = main;
        nextSeason = Map.copyOf(times);
        allAt = all;
    }

    void clear() { restore(List.of(), 0, Map.of(), 0); }
    long mainAt() { return mainAt; }
    long allAt() { return allAt; }
    List<String> current() { return current; }
    Map<String, OptionalLong> nextSeason() { return nextSeason; }
    long age(long now) { return now - Math.max(mainAt, allAt); }

    private static long month(long seconds) {
        var time = SkyblockCalendar.at(Instant.ofEpochSecond(seconds));
        return time.year() * 12L + time.date().season().ordinal();
    }

    /** When the SkyBlock month after a moment begins. The four crops change with it. */
    static long nextMonth(long seconds) {
        long month = SkyblockCalendar.DAYS_PER_MONTH * SkyblockCalendar.DAY_SECONDS;
        return seconds + month - Math.floorMod(seconds - SkyblockCalendar.EPOCH_SECOND, month);
    }

    /** Ted rounds down, to whole hours from an hour on. The change itself is at the start of a month. */
    private static long snap(long time, long delay) {
        long grain = delay % 86400 == 0 ? 86400 : delay % 3600 == 0 ? 3600 : 60;
        long change = nextMonth(time - 61);
        return change - time <= grain ? change : time;
    }

    /** When the current four end: the next crop of the schedule, or else the end of their month. */
    OptionalLong changesAt() {
        if (current.isEmpty()) return OptionalLong.empty();
        long month = nextMonth(mainAt);
        return OptionalLong.of(Math.min(month, endsAt().orElse(month)));
    }

    /** Moves on to the next four when their time has come and the schedule names all of them. */
    boolean roll(long now) {
        boolean moved = false;
        while (changesAt().orElse(Long.MAX_VALUE) <= now && !stale(allAt, now)) {
            long change = changesAt().orElseThrow();
            var four = nextSeason.entrySet().stream()
                    .filter(e -> Math.abs(e.getValue().orElse(0) - change) <= 60).map(Map.Entry::getKey).sorted().toList();
            if (four.size() != 4) break;
            current = four;
            mainAt = change;
            var rest = new HashMap<>(nextSeason);
            four.forEach(rest::remove);
            nextSeason = Map.copyOf(rest);
            moved = true;
        }
        return moved;
    }

    private static boolean stale(long read, long now) {
        return now < read || now - read > MAX_AGE || month(now) - month(read) >= 2;
    }

    OptionalLong endsAt() {
        return nextSeason.entrySet().stream().filter(e -> !current.contains(e.getKey()))
                .flatMapToLong(e -> e.getValue().stream()).min();
    }

    boolean outdated(long now) {
        if (current.isEmpty()) return nextSeason.isEmpty() || stale(allAt, now);
        return stale(mainAt, now) || changesAt().orElse(Long.MAX_VALUE) <= now;
    }

    List<String> upcoming(long now, long limit) {
        if (stale(allAt, now)) return List.of();
        return nextSeason.entrySet().stream().filter(e -> !current.contains(e.getKey()))
                .filter(e -> e.getValue().orElse(0) > now)
                .sorted(java.util.Comparator.<Map.Entry<String, OptionalLong>>comparingLong(e -> e.getValue().orElseThrow())
                        .thenComparing(Map.Entry::getKey))
                .limit(limit).map(e -> e.getKey() + " in " + countdown(e.getValue().orElseThrow() - now)).toList();
    }

    static String countdown(long seconds) {
        return SkyblockCalendar.countdown(java.time.Duration.ofSeconds(seconds));
    }
}
