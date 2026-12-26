package io.github.maltenn.skyblockultimate.features.world;

import java.util.EnumMap;
import java.util.Map;

/** One profile. Cycle ids prevent replayed chat or reactivation from repeating an alert. */
final class EggBook {
    enum State { UNKNOWN, READY, FOUND }
    private final Map<EggMeal, Long> seen = new EnumMap<>(EggMeal.class);
    private final Map<EggMeal, Long> found = new EnumMap<>(EggMeal.class);
    private final Map<EggMeal, Long> warned = new EnumMap<>(EggMeal.class);
    private long participation;
    private long count;

    long cycle(EggMeal meal, EggClock clock) {
        return Math.max(clock.lastSpawn(meal), seen.getOrDefault(meal, 0L));
    }

    long next(EggMeal meal, EggClock clock) {
        long cycle = cycle(meal, clock);
        if (cycle <= clock.now()) return clock.nextSpawn(meal);
        return cycle + EggClock.PERIOD < clock.end() ? cycle + EggClock.PERIOD : 0;
    }

    State state(EggMeal meal, EggClock clock) {
        long spawn = cycle(meal, clock);
        long last = found.getOrDefault(meal, 0L);
        if (last >= clock.start() && last >= spawn) return State.FOUND;
        if (spawn >= clock.start() && (seen.getOrDefault(meal, 0L) == spawn
                || participation >= clock.start() && spawn >= participation && spawn > last))
            return State.READY;
        return State.UNKNOWN;
    }

    boolean spawn(EggMeal meal, EggClock clock) {
        long id = clock.announced(meal);
        if (id == 0 || seen.getOrDefault(meal, 0L) == id || found.getOrDefault(meal, 0L) >= id) return false;
        seen.put(meal, id);
        return true;
    }

    void collect(EggMeal meal, EggClock clock, boolean realFind) {
        if (participation < clock.start()) {
            participation = clock.now();
            count = 0;
        }
        if (realFind && state(meal, clock) != State.FOUND) count++;
        found.put(meal, Math.max(clock.now(), cycle(meal, clock)));
    }

    long count(EggClock clock) {
        return participation >= clock.start() ? count : 0;
    }

    boolean warn(EggMeal meal, EggClock clock) {
        long spawn = cycle(meal, clock);
        if (state(meal, clock) != State.READY || warned.getOrDefault(meal, 0L) == spawn) return false;
        warned.put(meal, spawn);
        return true;
    }

    String encode() {
        var out = new StringBuilder(240).append(participation).append(',').append(count);
        for (var meal : EggMeal.values()) {
            out.append(',').append((long) seen.getOrDefault(meal, 0L)).append(',').append((long) found.getOrDefault(meal, 0L))
                    .append(',').append((long) warned.getOrDefault(meal, 0L));
        }
        return out.toString();
    }

    static EggBook decode(String text) {
        var book = new EggBook();
        String[] parts = text.split(",");
        if (parts.length != 2 + 3 * EggMeal.values().length) return book;
        try {
            book.participation = Long.parseLong(parts[0]);
            book.count = Long.parseLong(parts[1]);
            int i = 2;
            for (var meal : EggMeal.values())
                for (var map : java.util.List.of(book.seen, book.found, book.warned))
                    map.put(meal, Long.parseLong(parts[i++]));
            return book;
        } catch (NumberFormatException malformed) {
            return new EggBook();
        }
    }
}
