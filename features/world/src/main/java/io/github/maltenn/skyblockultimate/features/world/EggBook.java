package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.skyblock.MissedEggs;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** One profile. Cycle ids prevent replayed chat or reactivation from repeating an alert. */
final class EggBook {
    enum State { UNKNOWN, READY, FOUND }
    private final Map<EggMeal, Long> seen = new EnumMap<>(EggMeal.class);
    private final Map<EggMeal, Long> found = new EnumMap<>(EggMeal.class);
    private final Map<EggMeal, Long> warned = new EnumMap<>(EggMeal.class);
    private long participation;
    private long count;
    /** One letter for every egg of this Hunt that was replaced: found, missed, or away for a part of its time. */
    private static final char FOUND_IT = 'f', MISSED = 'm', AWAY = 'a';
    private final Map<EggMeal, StringBuilder> replaced = new EnumMap<>(EggMeal.class);
    private long hunt;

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

    /**
     * Writes down what became of the eggs that were replaced since the last call. Ask before a find is taken in: it
     * belongs to the egg that is out now.
     *
     * @param present since when the game has been running on this profile without a gap
     * @return whether an egg was written down
     */
    boolean settle(EggClock clock, long present) {
        boolean changed = false;
        if (hunt != clock.start()) {
            hunt = clock.start();
            replaced.clear();
            changed = true;
        }
        for (var meal : EggMeal.values()) {
            var letters = replaced.computeIfAbsent(meal, _ -> new StringBuilder());
            for (long spawn = clock.first(meal) + letters.length() * EggClock.PERIOD;
                    spawn + EggClock.PERIOD <= clock.now(); spawn += EggClock.PERIOD) {
                long last = found.getOrDefault(meal, 0L);
                // A find of a later egg says nothing about this one any more.
                boolean later = last >= spawn + EggClock.PERIOD;
                letters.append(last >= spawn && !later ? FOUND_IT : present <= spawn && !later ? MISSED : AWAY);
                changed = true;
            }
        }
        return changed;
    }

    /** The eggs of this Hunt that nobody is known to have found, oldest first. */
    List<MissedEggs.Egg> missed(EggClock clock) {
        var eggs = new ArrayList<MissedEggs.Egg>();
        if (hunt != clock.start()) return eggs;
        replaced.forEach((meal, letters) -> {
            for (int i = 0; i < letters.length(); i++) {
                if (letters.charAt(i) == FOUND_IT) continue;
                eggs.add(new MissedEggs.Egg(Instant.ofEpochSecond(clock.first(meal) + (i + 1) * EggClock.PERIOD),
                        letters.charAt(i) == MISSED));
            }
        });
        eggs.sort(Comparator.comparing(MissedEggs.Egg::at));
        return eggs;
    }

    String encode() {
        var out = new StringBuilder(240).append(participation).append(',').append(count);
        for (var meal : EggMeal.values()) {
            out.append(',').append((long) seen.getOrDefault(meal, 0L)).append(',').append((long) found.getOrDefault(meal, 0L))
                    .append(',').append((long) warned.getOrDefault(meal, 0L));
        }
        out.append(';').append(hunt);
        for (var meal : EggMeal.values()) out.append(',').append(replaced.getOrDefault(meal, new StringBuilder()));
        return out.toString();
    }

    static EggBook decode(String text) {
        var book = new EggBook();
        String[] halves = text.split(";", 2);
        String[] parts = halves[0].split(",");
        if (parts.length != 2 + 3 * EggMeal.values().length) return book;
        try {
            book.participation = Long.parseLong(parts[0]);
            book.count = Long.parseLong(parts[1]);
            int i = 2;
            for (var meal : EggMeal.values())
                for (var map : java.util.List.of(book.seen, book.found, book.warned))
                    map.put(meal, Long.parseLong(parts[i++]));
            // Saves from before this list have one half only.
            if (halves.length == 2) book.readReplaced(halves[1].split(",", -1));
            return book;
        } catch (NumberFormatException malformed) {
            return new EggBook();
        }
    }

    private void readReplaced(String[] parts) {
        if (parts.length != 1 + EggMeal.values().length) return;
        hunt = Long.parseLong(parts[0]);
        for (var meal : EggMeal.values()) {
            String letters = parts[1 + meal.ordinal()];
            // Damaged: all of it is unknown, and is written down again.
            replaced.put(meal, new StringBuilder(letters.matches("[fma]{0,64}") ? letters : ""));
        }
    }
}
