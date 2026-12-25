package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

final class SpookyBook {
    static final long DUPLICATE_MS = 2000;
    private static final long TAIL_MS = 300_000;
    private final Map<String, Long> appearances = new HashMap<>();
    private String kind;
    private long sidebarEnd = Long.MIN_VALUE;
    private long resultEnd = Long.MIN_VALUE;
    private long activeUntil = Long.MIN_VALUE;
    private long sampledAt;
    private long elapsed;
    private long base = -1;
    private long previous = -1;
    private SpookyPatterns.Candy candy;
    private long score;
    private long position;
    private long chests;
    private boolean here;

    /** A warp goes on with the same festival, but the last chest stands on the server just left. */
    void arrive(long now) {
        here = false;
        // Time away from SkyBlock is no hunting time. A warp itself takes seconds.
        if (now - sampledAt > 60_000) sampledAt = now;
    }

    boolean chest(String next, long now) {
        Long last = appearances.get(next);
        if (last != null && now - last < DUPLICATE_MS) return false;
        kind = next;
        here = true;
        chests++;
        appearances.put(next, now);
        return true;
    }

    String kind() { return kind; }

    long since(long now) {
        return kind == null ? -1 : Math.max(0, now - appearances.get(kind)) / 1000;
    }

    boolean up(long now, long window) {
        return here && since(now) < window;
    }

    void sidebar(long seconds, long now) {
        sidebarEnd = now + seconds * 1000;
    }

    long refresh(long now) { return refresh(now, SkyblockEvent.SPOOKY_FESTIVAL::current); }

    /**
     * Account only for the part of a long tick that was covered by a festival. The book outlives a warp, so it is
     * asked with the festivals instead of holding on to the session they come from.
     * @param festivals the festival that runs or comes next: Foxy can add one
     */
    long refresh(long now, Function<Instant, SkyblockEvent.Window> festivals) {
        if (activeUntil > sampledAt) elapsed += Math.max(0, Math.min(now, activeUntil) - sampledAt);
        sampledAt = now;
        long end = sidebarEnd;
        if (end <= now) {
            var instant = Instant.ofEpochMilli(now);
            var festival = festivals.apply(instant);
            if (festival.isActive(instant)) end = festival.end().toEpochMilli();
        }
        activeUntil = end > now || kind == null ? end : appearances.get(kind) + TAIL_MS;
        return end > now ? (end - now + 999) / 1000 : -1;
    }

    boolean active(long now) { return now < activeUntil; }

    /** Chests this book saw, over the same time as its average: the tracker's count can be older. */
    long chests() { return chests; }

    long average(long chests) {
        return chests < 2 ? -1 : elapsed / 1000 / chests;
    }

    void read(SpookyPatterns.Candy reading) {
        candy = reading;
        if (reading == null) return;
        if (base < 0 || reading.points() < previous) base = reading.points();
        previous = reading.points();
    }

    SpookyPatterns.Candy candy() { return candy; }
    long gained() { return candy == null ? -1 : candy.points() - base; }

    void result(long points, long rank, long now) {
        score = points;
        position = rank;
        resultEnd = now + TAIL_MS;
    }

    boolean finished(long now) { return now < resultEnd; }
    long score() { return score; }
    long position() { return position; }
}
