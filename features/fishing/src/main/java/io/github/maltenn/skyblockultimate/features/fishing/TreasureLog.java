package io.github.maltenn.skyblockultimate.features.fishing;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;

/** Delay misses until chat has had its chance. A recast alone never closes the window. */
final class TreasureLog {
    static final Duration WINDOW = Duration.ofSeconds(3);
    static final Duration DYE_WINDOW = Duration.ofSeconds(10);

    interface Store {
        void add(String key, long amount);
        String read(String key);
        void write(String key, String value);
    }

    enum Source { CHAT, ITEM }
    record Catch(TreasureGrade grade, long streak, long dryBefore) {}
    record Dye(long treasuresSince, long reelsSince) {}

    private final Store store;
    private Instant pending, lastTreasure, lastDye;
    /** This session's streaks, kept apart so that they can outlive a feature restart. */
    static final class Run {
        private long streak, best, others;
        String last;
    }
    private Run run;

    TreasureLog(Store store) {
        this(store, new Run());
    }

    TreasureLog(Store store, Run run) {
        this.store = store;
        this.run = run;
    }

    /** Continue with the streaks of the profile that was just identified. */
    void resume(Run next) {
        pending = lastTreasure = lastDye = null;
        run = next;
    }

    void reset() {
        pending = lastTreasure = lastDye = null;
        run.streak = run.best = run.others = 0;
        run.last = null;
    }

    private long read(String key) {
        try {
            return Math.max(0, Long.parseLong(store.read(key)));
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private void write(String key, long number) {
        store.write(key, Long.toString(number));
    }

    private static long next(long n) {
        return n == Long.MAX_VALUE ? n : n + 1;
    }

    void reel(Instant now) {
        if (pending != null) finish(null);
        pending = now;
        store.add("reels", 1);
        write("dry_dye", next(dryDye()));
    }

    void expire(Instant now) {
        if (pending != null && Duration.between(pending, now).compareTo(WINDOW) > 0) finish(null);
    }

    private void finish(TreasureGrade grade) {
        pending = null;
        write("dry_any", grade == null ? next(dryAny()) : 0);
        write("dry_great", grade == null || grade == TreasureGrade.GOOD ? next(dryGreat()) : 0);
        write("dry_outstanding", grade == TreasureGrade.OUTSTANDING ? 0 : next(dryOutstanding()));
        if (grade == null) {
            run.streak = 0;
            return;
        }
        store.add("matched", 1);
        run.streak = next(run.streak);
        run.best = Math.max(run.best, run.streak);
        if (run.streak > bestProfile()) write("best_streak", run.streak);
    }

    Catch treasure(TreasureGrade grade, long value, Instant now) {
        expire(now);
        long before = dryAny();
        if (pending != null && !now.isBefore(pending)) finish(grade);
        lastTreasure = now;
        write("treasures_since_dye", next(read("treasures_since_dye")));
        store.add(grade.name().toLowerCase(Locale.ROOT), 1);
        credit(value);
        return new Catch(grade, run.streak, before);
    }

    void credit(long value) {
        if (value > 0) store.add("value", value);
        else store.add("unpriced", 1);
    }

    private static boolean recent(Instant start, Instant now) {
        return start != null && !now.isBefore(start)
                && Duration.between(start, now).compareTo(DYE_WINDOW) <= 0;
    }

    Optional<Dye> dye(Instant now, Source source) {
        if (!recent(lastTreasure, now)) {
            if (source == Source.CHAT) run.others = next(run.others);
            return Optional.empty();
        }
        if (recent(lastDye, now)) return Optional.empty();
        // Both sources belong to the catch window, even when the first arrives near its end.
        lastDye = lastTreasure;
        var result = new Dye(read("treasures_since_dye"), dryDye());
        store.add("dye", 1);
        write("dry_dye", 0);
        write("treasures_since_dye", 0);
        return Optional.of(result);
    }

    long others() { return run.others; }
    long dryAny() { return read("dry_any"); }
    long dryGreat() { return read("dry_great"); }
    long dryOutstanding() { return read("dry_outstanding"); }
    long dryDye() { return read("dry_dye"); }
    long streak() { return run.streak; }
    long bestSession() { return run.best; }
    long bestProfile() { return read("best_streak"); }
}
