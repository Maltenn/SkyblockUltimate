package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.features.fishing.RecordBook.Record.*;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

final class RecordBook {
    // One real hour plus five minutes for late messages and timing differences.
    static final Duration FESTIVAL_SPAN = Duration.ofMinutes(65);
    // Feesh SeaCreatures.kt marks this species as unable to Double Hook.
    private static final Set<String> INELIGIBLE = Set.of("puddle_jumper");
    private static final String OPENED = "festival.opened";

    interface Store {
        /** Returns null for a missing label. Zero is a valid timestamp and previous best. */
        String read(String key);
        void write(String key, String text);
        void remove(String key);
    }

    enum Record {
        DOUBLE_HOOK("double_hook", "Double Hook"), TREASURE("treasure", "Treasure"),
        GREAT("great", "Great or better"), OUTSTANDING("outstanding", "Outstanding"),
        FESTIVAL_SHARKS("festival_sharks", "Sharks"), FESTIVAL_GREAT_WHITES("festival_great_whites", "Great White");

        private final String id;
        private final String label;

        Record(String id, String label) {
            this.id = id;
            this.label = label;
        }

        String id() { return id; }
        String label() { return label; }
    }

    sealed interface Event {}
    record NewBest(Record record, long value, long previous, Optional<Instant> previousAt) implements Event {}
    record StreakEnded(Record record, long length, boolean wasBest, long previous,
                       Optional<Instant> previousAt) implements Event {}
    record FestivalEnded(Map<String, Long> counts, long total, long greatWhites, long previousBest,
                         long previousWhiteBest, boolean newBest, boolean whiteNewBest, String source) implements Event {}

    private final Store store;

    RecordBook(Store store) {
        this.store = store;
    }

    void resetRuntime() {
        // All run state reads through the profile-aware store. There is no local cache to invalidate.
    }

    private Optional<Instant> time(String key) {
        String text = store.read(key);
        if (text == null) return Optional.empty();
        try {
            long millis = Long.parseLong(text);
            return millis < 0 ? Optional.empty() : Optional.of(Instant.ofEpochMilli(millis));
        } catch (NumberFormatException ignored) {
            return Optional.empty();
        }
    }

    private long read(String key) {
        String text = store.read(key);
        if (text == null) return 0;
        try {
            return Math.max(0, Long.parseLong(text));
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private void write(String key, long value) {
        store.write(key, Long.toString(value));
    }

    long best(Record r) { return read("best." + r.id()); }
    Optional<Instant> bestAt(Record r) { return time("best." + r.id() + ".at"); }
    boolean festivalOpen() { return time(OPENED).isPresent(); }

    Map<String, Long> festivalCounts() {
        if (!festivalOpen()) return Map.of();
        return Map.of("nurse_shark", read("festival.nurse_shark"), "blue_shark", read("festival.blue_shark"),
                "tiger_shark", read("festival.tiger_shark"), "great_white_shark", read("festival.great_white_shark"));
    }

    long current(Record r) {
        return switch (r) {
            case FESTIVAL_SHARKS -> festivalCounts().values().stream().mapToLong(Long::longValue).sum();
            case FESTIVAL_GREAT_WHITES -> festivalCounts().getOrDefault("great_white_shark", 0L);
            default -> read("streak." + r.id());
        };
    }

    // Persist the displaced best until the run ends. This also prevents duplicate alerts after a restart.
    private boolean improved(Record r) {
        return store.read("previous." + r.id()) != null;
    }

    private long previous(Record r) {
        return improved(r) ? read("previous." + r.id()) : best(r);
    }

    private void clearPrevious(Record r) {
        store.remove("previous." + r.id());
        store.remove("previous." + r.id() + ".at");
    }

    private void checkBest(Record r, Instant now, List<Event> events) {
        long value = current(r);
        long old = best(r);
        if (value <= old) return;
        if (!improved(r)) {
            write("previous." + r.id(), old);
            bestAt(r).ifPresent(at -> write("previous." + r.id() + ".at", at.toEpochMilli()));
            events.add(new NewBest(r, value, old, bestAt(r)));
        }
        write("best." + r.id(), value);
        write("best." + r.id() + ".at", now.toEpochMilli());
    }

    private void streak(Record r, boolean extend, Instant now, List<Event> events) {
        long length = current(r);
        String key = "streak." + r.id();
        if (extend) {
            write(key, length + 1);
            checkBest(r, now, events);
        } else if (length > 0) {
            events.add(new StreakEnded(r, length, improved(r), previous(r), time("previous." + r.id() + ".at")));
            store.remove(key);
            clearPrevious(r);
        }
    }

    List<Event> caught(CatchJoin.Catch c, Instant now) {
        var events = new ArrayList<Event>();
        boolean treasure = c.kind() == CatchJoin.Kind.TREASURE || c.kind() == CatchJoin.Kind.JUNK;
        streak(TREASURE, treasure, now, events);
        if (treasure) {
            boolean outstanding = !c.musical() && c.grade() == TreasureGrade.OUTSTANDING;
            streak(GREAT, outstanding || (!c.musical() && c.grade() == TreasureGrade.GREAT), now, events);
            streak(OUTSTANDING, outstanding, now, events);
        }
        return events;
    }

    List<Event> seaCreature(String speciesKey, String category, int count, Instant now) {
        var events = new ArrayList<Event>();
        if (!INELIGIBLE.contains(speciesKey)) streak(DOUBLE_HOOK, count == 2, now, events);
        if (category.equals("festival")) {
            events.addAll(expire(now));
            if (!festivalOpen()) write(OPENED, now.toEpochMilli());
            String key = "festival." + speciesKey;
            write(key, read(key) + count);
            checkBest(FESTIVAL_SHARKS, now, events);
            checkBest(FESTIVAL_GREAT_WHITES, now, events);
        }
        return events;
    }

    List<Event> expire(Instant now) {
        if (time(OPENED).filter(start -> now.isAfter(start.plus(FESTIVAL_SPAN))).isPresent()) {
            return festivalEnded(now, "timeout");
        }
        return List.of();
    }

    List<Event> festivalEnded(Instant now, String source) {
        if (!festivalOpen()) return List.of();
        var counts = festivalCounts();
        var summary = new FestivalEnded(counts, current(FESTIVAL_SHARKS), current(FESTIVAL_GREAT_WHITES),
                previous(FESTIVAL_SHARKS), previous(FESTIVAL_GREAT_WHITES),
                improved(FESTIVAL_SHARKS), improved(FESTIVAL_GREAT_WHITES), source);
        store.remove(OPENED);
        counts.keySet().forEach(key -> store.remove("festival." + key));
        clearPrevious(FESTIVAL_SHARKS);
        clearPrevious(FESTIVAL_GREAT_WHITES);
        return List.of(summary);
    }
}
