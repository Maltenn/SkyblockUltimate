package io.github.maltenn.skyblockultimate.core.data;

import java.time.Instant;
import java.time.InstantSource;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.LongSupplier;
import java.util.stream.Collectors;

/**
 * Compares the PC clock with the {@code Date} header of answers the mod downloads anyway. A header is exact to a second
 * and the answer took some time, so each gives a range for the difference. A cached answer can carry an old date, with
 * or without an {@code Age}, and an old date only ever makes the PC look fast: every recent answer has to say so before
 * that is believed. Download threads write, the client thread reads.
 */
public final class ServerTime {
    private static final int ENOUGH = 3;
    private static final int KEPT = 16;
    private static final long SLOWEST_MS = 5_000;
    private static final long OLDEST_SECONDS = 10;
    /** The PC clock against one that never jumps: more than this and somebody set it, or the PC slept. */
    private static final long JUMP_MS = 2_000;

    /** Both clocks at one moment. */
    record Moment(Instant pc, long nanos) {
        private long apart() {
            return pc.toEpochMilli() - nanos / 1_000_000;
        }

        private boolean jumped(Moment later) {
            return Math.abs(later.apart() - apart()) > JUMP_MS;
        }
    }

    /** The PC is at least {@code low} and at most {@code high} ms ahead; an old answer says nothing about the first. */
    private record Range(String host, long low, long high, boolean fresh) {}

    private final InstantSource clock;
    private final LongSupplier nanos;
    private final Deque<Range> ranges = new ArrayDeque<>();
    private Moment last;
    private OptionalLong off = OptionalLong.empty();

    public ServerTime() {
        this(InstantSource.system(), System::nanoTime);
    }

    ServerTime(InstantSource clock, LongSupplier nanos) {
        this.clock = clock;
        this.nanos = nanos;
    }

    /** Take one when a request goes out. */
    Moment now() {
        return new Moment(clock.instant(), nanos.getAsLong());
    }

    /**
     * Call when the headers are there.
     *
     * @param age the {@code Age} header: how many seconds a cache has had the answer
     */
    synchronized void answer(String host, Optional<String> date, Optional<String> age, Moment sent) {
        Moment here = now();
        forgetAfterJump(here);
        long tookMs = (here.nanos - sent.nanos) / 1_000_000;
        if (date.isEmpty() || tookMs > SLOWEST_MS || sent.jumped(here)) return;
        long server;
        long old;
        try {
            server = ZonedDateTime.parse(date.get(), DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli();
            old = Math.max(0, Long.parseLong(age.orElse("0").strip()));
        } catch (DateTimeParseException | NumberFormatException unreadable) {
            return;
        }
        boolean fresh = old <= OLDEST_SECONDS;
        long ahead = sent.pc.toEpochMilli() - server;
        ranges.addLast(new Range(host, fresh ? ahead - 1000 - old * 1000 : 0, ahead + tookMs, fresh));
        if (ranges.size() > KEPT) ranges.removeFirst();
        last = here;
        off = compare();
    }

    /**
     * The smallest difference that fits, in whole seconds, above zero when the PC is ahead. Empty until two hosts agree,
     * and again after the PC clock was set.
     */
    public synchronized OptionalLong offSeconds() {
        forgetAfterJump(now());
        return off;
    }

    private void forgetAfterJump(Moment here) {
        if (last == null || !last.jumped(here)) return;
        ranges.clear();
        last = null;
        off = OptionalLong.empty();
    }

    private OptionalLong compare() {
        if (!enough(ranges)) return OptionalLong.empty();
        // No answer can come from the future, so a slow clock shows with old answers too. Two hosts have to show it.
        long slow = ranges.stream().collect(Collectors.toMap(Range::host, Range::high, Math::min)).values().stream()
                .sorted().skip(1).findFirst().orElse(0L);
        if (slow < 0) return OptionalLong.of(slow / 1000);
        var fresh = ranges.stream().filter(Range::fresh).toList();
        if (!enough(fresh)) return OptionalLong.empty();
        long fast = fresh.stream().mapToLong(Range::low).min().orElse(0);
        return OptionalLong.of(Math.max(0, fast) / 1000);
    }

    private static boolean enough(Collection<Range> ranges) {
        return ranges.size() >= ENOUGH && ranges.stream().map(Range::host).distinct().count() >= 2;
    }
}
