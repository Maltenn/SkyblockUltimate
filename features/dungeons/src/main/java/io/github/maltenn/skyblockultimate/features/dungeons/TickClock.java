package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.ConnectionSample;
import io.github.maltenn.skyblockultimate.api.skyblock.ServerHeartbeat;
import java.util.OptionalDouble;

/**
 * Server ticks since the current chat anchor. Counts heartbeats one by one when every one since the
 * anchor was seen, and otherwise falls back to the rolling once-per-second server-time baseline.
 */
final class TickClock {
    enum Source { EXACT, SERVER, PROJECTED, CLIENT }
    record Reading(double ticks, Source source) {}

    private ServerClock server = new ServerClock();
    private ConnectionSample latest;
    private long lastEnd, anchor, previousAt, base, resyncs;
    private double prefix;
    private Reading previous;
    /** Latest heartbeat count and when it was read, then the count at the anchor. -1 is unknown. */
    private long beats = -1, beatAt, anchorBeats = -1;
    private Long worldBase;
    private long windowBeats;
    private boolean distrusted;

    void accept(ServerHeartbeat beat, long clientMillis) {
        if (beats >= 0 && beat.count() != beats + 1) anchorBeats = -1;
        beats = beat.count();
        beatAt = clientMillis;
    }

    void clear() {
        server = new ServerClock();
        previous = null;
        latest = null;
        resyncs = 0;
        anchorBeats = -1;
        worldBase = null;
        distrusted = false;
    }

    /** Heartbeats that stop or double while the world clock runs on are not ticks. */
    private void verify(ConnectionSample sample) {
        if (sample.serverTicks() == null) return;
        windowBeats += sample.serverTicks();
        if (sample.gameTime() == null) return;
        long world = worldBase == null ? -1 : sample.gameTime() - worldBase;
        long drift = Math.abs(world - windowBeats);
        // A world clock that stands still or jumps (a warp) proves nothing.
        if (world > 0 && drift <= 300) {
            // Arrivals inside a window shift both counts by up to a second.
            if (drift > 40) {
                distrusted = true;
                anchorBeats = -1;
            } else if (world < 200) return;
            else distrusted = false;
        } else if (world == 0) return;
        worldBase = sample.gameTime();
        windowBeats = 0;
    }

    void accept(ConnectionSample sample, long clientMillis) {
        if (sample.fresh()) clear();
        verify(sample);
        latest = sample;
        lastEnd = clientMillis;
        server.accept(sample.atMillis(), sample.gameTime(), sample.gameTimeAtMillis(),
                sample.serverTicks(), sample.windowMillis(), clientMillis, sample.fresh());
        // Bank only closed intervals, leaving room for corrections before samples age out.
        if (previous != null && lastEnd - base >= 20_000) {
            long cut = lastEnd - 5000;
            var elapsed = server.ticksBetween(base, cut);
            if (elapsed.isPresent() && cutoff(lastEnd) >= cut) {
                prefix += elapsed.getAsDouble();
                base = cut;
            }
        }
    }

    Reading since(long anchorMillis, long nowMillis) {
        if (previous == null || anchor != anchorMillis) {
            anchor = base = anchorMillis;
            prefix = 0;
            previous = null;
            // Bound within the chat dispatch. A heartbeat since the anchor would be lost.
            anchorBeats = beats >= 0 && !distrusted && beatAt <= anchorMillis ? beats : -1;
        } else if (nowMillis < previousAt) {
            return previous;
        }
        Reading next = anchorBeats >= 0 ? new Reading(beats - anchorBeats, Source.EXACT) : read(nowMillis);
        if (previous != null && previous.ticks - next.ticks >= 3) resyncs++;
        previous = next;
        previousAt = nowMillis;
        return next;
    }

    private long cutoff(long now) {
        Long age = latest.sinceTickMillis();
        return age != null && age > 250 ? Math.min(now, lastEnd - age) : now;
    }

    private Reading read(long now) {
        if (latest != null) {
            long until = cutoff(now);
            var measured = server.ticksBetween(base, until);
            if (measured.isPresent()) return new Reading(prefix + measured.getAsDouble(), Source.SERVER);
            if (until < now) {
                // During a long stall even the last heartbeat can leave the sample buffer.
                if (until <= base) return new Reading(prefix, Source.PROJECTED);
                if (previous != null && previousAt >= until) return previous;
                return new Reading(prefix + (until - base) / 50.0, Source.CLIENT);
            }
            if (until >= lastEnd && until - lastEnd <= 2000) {
                var closed = server.ticksBetween(base, lastEnd);
                if (closed.isPresent()) {
                    return new Reading(prefix + closed.getAsDouble() + (until - lastEnd) / 50.0, Source.PROJECTED);
                }
                if (base == lastEnd && (latest.serverTicks() != null || latest.gameTime() != null)) {
                    return new Reading(prefix + (until - base) / 50.0, Source.PROJECTED);
                }
            }
        }
        return new Reading(Math.max(0, now - anchor) / 50.0, Source.CLIENT);
    }

    /** Exact when {@code from} is the anchor of an exact count, else measured afterwards from samples. */
    OptionalDouble ticksBetween(long from, long to) {
        if (previous != null && anchor == from && anchorBeats >= 0) return OptionalDouble.of(since(from, to).ticks);
        return server.ticksBetween(from, to);
    }

    OptionalDouble lagMillis(long anchorMillis, long nowMillis) {
        var reading = since(anchorMillis, nowMillis);
        return reading.source == Source.CLIENT ? OptionalDouble.empty()
                : OptionalDouble.of(previousAt - anchorMillis - reading.ticks * 50);
    }

    long resyncs() { return resyncs; }
}
