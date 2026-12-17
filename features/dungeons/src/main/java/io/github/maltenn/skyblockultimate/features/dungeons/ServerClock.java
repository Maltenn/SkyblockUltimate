package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.ArrayDeque;
import java.util.OptionalDouble;

/** Packet timestamps and the feature clock have unrelated epochs. */
final class ServerClock {
    private record Point(long at, long ticks) {}
    private record Sample(Point world, long end, long width, Integer beats) {}
    private final ArrayDeque<Sample> samples = new ArrayDeque<>();
    private Point last;

    void accept(long sampleAtMillis, Long gameTime, Long gameTimeAtMillis, Integer serverTicks,
                long windowMillis, long clientMillis, boolean fresh) {
        if (fresh || !samples.isEmpty() && clientMillis < samples.getLast().end) {
            samples.clear();
            last = null;
        }
        Point point = null;
        if (gameTime != null && gameTimeAtMillis != null) {
            long at = clientMillis - (sampleAtMillis - gameTimeAtMillis);
            if (last != null && gameTime != last.ticks && (gameTime < last.ticks || at <= last.at
                    || Math.abs((double) gameTime - last.ticks - (at - last.at) / 50.0) > 300)) {
                samples.clear();
                serverTicks = null;
                last = null;
            }
            if (last == null || at > last.at && gameTime != last.ticks) {
                point = new Point(at, gameTime);
                last = point;
            }
        }
        samples.addLast(new Sample(point, clientMillis, windowMillis, serverTicks));
        if (samples.size() > 30) samples.removeFirst();
    }

    OptionalDouble ticksBetween(long clientFrom, long clientTo) {
        if (clientTo <= clientFrom) return OptionalDouble.empty();
        double first = world(clientFrom);
        double end = world(clientTo);
        if (end >= first) return OptionalDouble.of(end - first);

        long cursor = clientFrom;
        double total = 0;
        for (Sample s : samples) {
            if (s.beats == null || s.beats < 0 || s.width <= 0 || s.end <= cursor) continue;
            if (s.end - s.width > cursor) break;
            long until = Math.min(clientTo, s.end);
            total += (double) s.beats * (until - cursor) / s.width;
            cursor = until;
            if (cursor == clientTo) return OptionalDouble.of(total);
        }
        return OptionalDouble.empty();
    }

    // Allow a short projection to the chat line between once-per-second packets.
    private double world(long time) {
        Point left = null;
        Point right = null;
        for (Sample sample : samples) {
            if (sample.world == null) continue;
            left = right;
            right = sample.world;
            if (left != null && right.at >= time) break;
        }
        if (left == null || time < left.at || time - right.at > 2000) return Double.NaN;
        return left.ticks + (double) (right.ticks - left.ticks) * (time - left.at) / (right.at - left.at);
    }
}
