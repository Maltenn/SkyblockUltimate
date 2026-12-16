package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.ArrayDeque;
import java.util.Deque;

/** Up to one minute of consecutive decreasing lore samples. */
final class QuiverRate {
    private record Sample(long time, long count) { }
    private final Deque<Sample> samples = new ArrayDeque<>();

    void reset() {
        samples.clear();
    }

    void observe(long time, long count) {
        expire(time);
        Sample last = samples.peekLast();
        if (last != null) {
            if (last.count() == count) return;
            if (last.count() < count || time < last.time()) reset();
            else if (time == last.time()) samples.removeLast();
        }
        samples.addLast(new Sample(time, count));
    }

    double perMinute(long time) {
        expire(time);
        if (samples.size() < 2) return 0;
        Sample start = samples.getFirst();
        Sample end = samples.getLast();
        if (end.time() - start.time() < 1000) return 0; // Ignore sub-second packet bursts.
        return (start.count() - end.count()) * 60000.0 / (end.time() - start.time());
    }

    private void expire(long time) {
        while (!samples.isEmpty() && time - samples.getFirst().time() > 60000) samples.removeFirst();
    }
}
