package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.ConnectionSample;
import java.util.ArrayDeque;

/** Rolling counter deltas, with a separate heartbeat estimate when time packets stop. */
final class ServerRate {
    record Point(long ticks, long at) {
        boolean discontinuity(Point before) {
            return ticks < before.ticks || at <= before.at || ticks - before.ticks > .03 * (at - before.at) + 40;
        }
    }

    private final ArrayDeque<Point> times = new ArrayDeque<>();
    private final ArrayDeque<Point> beats = new ArrayDeque<>();
    private Point previous;
    private long changedAt, totalTicks, totalMillis, beatTicks, beatMillis;
    private boolean seen;
    private Double tps, now;
    private String source;

    void accept(ConnectionSample s, long seconds) {
        if (s.fresh()) {
            times.clear();
            beats.clear();
            previous = null;
            seen = false;
            totalTicks = totalMillis = beatTicks = beatMillis = 0;
        }
        if (s.gameTime() != null && s.gameTimeAtMillis() != null) {
            var point = new Point(s.gameTime(), s.gameTimeAtMillis());
            if (previous == null || point.discontinuity(previous)
                    || point.ticks == previous.ticks && point.at - changedAt > 5000) {
                times.clear();
                changedAt = point.at;
            } else {
                if (point.ticks != previous.ticks) changedAt = point.at;
                totalTicks += point.ticks - previous.ticks;
                totalMillis += point.at - previous.at;
            }
            times.add(point);
            previous = point;
        }
        if (s.serverTicks() != null && s.windowMillis() > 0) {
            seen |= s.serverTicks() > 0;
            if (seen) {
                beatTicks += s.serverTicks();
                beatMillis += s.windowMillis();
                beats.add(new Point(s.serverTicks(), s.windowMillis()));
            }
        }
        long span = seconds * 1000;
        // Anchor to packet time, not window close. Even a 1 ms offset would otherwise
        // make the minimum three-second setting unusable. Keep one bracketing point.
        if (!times.isEmpty() && s.atMillis() - times.getLast().at > span) times.clear();
        while (times.size() > 3 && times.getLast().at - times.getFirst().at > span) {
            Point first = times.removeFirst();
            if (times.getLast().at - times.getFirst().at < 3000) {
                times.addFirst(first);
                break;
            }
        }
        tps = now = null;
        source = null;
        long millis = 0, ticks = 0;
        for (Point b : beats) {
            millis += b.at;
            ticks += b.ticks;
        }
        while (!beats.isEmpty() && millis - beats.getFirst().at >= span) {
            var b = beats.removeFirst();
            millis -= b.at;
            ticks -= b.ticks;
        }
        if (!times.isEmpty()) {
            var end = times.getLast();
            for (var it = times.descendingIterator(); it.hasNext();) {
                var p = it.next();
                if (end.at - p.at >= 1500) {
                    now = rate(end.ticks - p.ticks, end.at - p.at);
                    break;
                }
            }
            var start = times.getFirst();
            if (times.size() >= 3 && end.at - start.at >= 3000) {
                tps = rate(end.ticks - start.ticks, end.at - start.at);
                source = "time";
            }
        } else if (millis >= 3000 && s.serverTicks() != null && s.serverTicks() > 0) {
            tps = rate(ticks, millis);
            source = "ticks";
        }
    }

    private static double rate(long ticks, long millis) {
        return Math.clamp(1000.0 * ticks / millis, 0, 20);
    }

    Double tps() { return tps; }
    Double tpsNow() { return now; }
    String source() { return source; }

    Double sessionAverage() {
        if (totalMillis >= 3000) return rate(totalTicks, totalMillis);
        if (beatMillis >= 3000) return rate(beatTicks, beatMillis);
        return null;
    }
}
