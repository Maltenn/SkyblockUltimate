package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.ConnectionSample;
import java.util.OptionalDouble;

/** Keeps a rolling server-time baseline for the current chat anchor. */
final class TickClock {
    enum Source { SERVER, PROJECTED, CLIENT }
    record Reading(double ticks, Source source) {}

    private ServerClock server = new ServerClock();
    private ConnectionSample latest;
    private long lastEnd, anchor, previousAt, base, resyncs;
    private double prefix;
    private Reading previous;

    void clear() {
        server = new ServerClock();
        previous = null;
        latest = null;
        resyncs = 0;
    }

    void accept(ConnectionSample sample, long clientMillis) {
        if (sample.fresh()) clear();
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
        } else if (nowMillis < previousAt) {
            return previous;
        }
        Reading next = read(nowMillis);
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

    OptionalDouble lagMillis(long anchorMillis, long nowMillis) {
        var reading = since(anchorMillis, nowMillis);
        return reading.source == Source.CLIENT ? OptionalDouble.empty()
                : OptionalDouble.of(previousAt - anchorMillis - reading.ticks * 50);
    }

    long resyncs() { return resyncs; }
}
