package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What stands on the {@link Now} line: the most urgent rank first, in a rank what has the least time left. News without
 * a clock is read for twenty seconds, counted only while it stands first, and then stays away.
 */
final class NowQueue {
    /** Most urgent first. The last two wait for the end of a fight. */
    enum Rank {
        LOSING, YOURS, PARTY, EFFECT, EVENT;

        boolean inFight() {
            return compareTo(PARTY) <= 0;
        }
    }

    /**
     * @param key names the thing: the same key is the same news, also after a warp
     * @param millis time left on its clock, {@link #READ} for news to read once, {@link #STANDS} for as long as it is true
     */
    record Note(String key, Rank rank, Now.Row row, long millis) {}

    static final long READ = -1;
    static final long STANDS = Long.MAX_VALUE;
    static final long READ_MILLIS = 20_000;
    /** News gone for longer than a warp takes is over: when it comes again, it is new. */
    private static final long GONE_MILLIS = 60_000;
    /** The longest time one look counts for, so that a warp or a frozen game does not count as reading. */
    private static final long MOST_MILLIS = 2_000;

    private static final class Read {
        long shown;
        long seen;
    }

    private final Map<String, Read> read = new HashMap<>();
    private String first = "";
    private long looked;

    /** Call about once a second with everything there is to say now. */
    List<Note> look(List<Note> all, boolean fight, long now) {
        Read reading = read.get(first);
        if (reading != null) reading.shown += Math.clamp(now - looked, 0, MOST_MILLIS);
        looked = now;
        for (Note note : all) {
            if (note.millis == READ) read.computeIfAbsent(note.key, ignored -> new Read()).seen = now;
        }
        if (!read.isEmpty()) read.values().removeIf(r -> Math.abs(now - r.seen) > GONE_MILLIS);
        List<Note> shown = all.isEmpty() ? all : all.stream()
                .filter(note -> (!fight || note.rank.inFight()) && left(note) > 0)
                .sorted(Comparator.comparing(Note::rank).thenComparingLong(this::left).thenComparing(Note::key)).toList();
        first = shown.isEmpty() ? "" : shown.getFirst().key;
        return shown;
    }

    private long left(Note note) {
        return note.millis == READ ? READ_MILLIS - read.get(note.key).shown : note.millis;
    }
}
