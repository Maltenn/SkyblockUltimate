package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.ArrayDeque;

/** A wait can span connections and several independent measurements of speed. */
final class QueueBook {
    private record Point(long at, long position) {}
    record Reading(long position, long waitedMillis, double perMinute, Long etaMillis) {}
    record Arrival(long firstPosition, long waitedMillis) {}

    private final ArrayDeque<Point> points = new ArrayDeque<>();
    private Point start;
    private long lastSeen;
    private Long stopped, restarted;

    boolean running() { return start != null; }

    void stop(long now) {
        if (!running() || stopped != null) return;
        if (now - lastSeen >= 120_000) forget();
        else stopped = now;
    }

    void restart(long now) {
        if (stopped == null) return;
        if (now - stopped >= 60_000) forget();
        else restarted = now;
    }

    /** Returns true only for the first sighting of a new wait. */
    boolean seen(long now, long position) {
        if (stopped != null) {
            if (now - stopped >= 60_000 || position - points.getLast().position > 10) forget();
            stopped = restarted = null;
        } else if (now - lastSeen >= 120_000) {
            forget();
        }
        lastSeen = now;
        if (!running()) {
            start = new Point(now, position);
            points.add(start);
            return true;
        }
        if (points.getLast().position == position) return false;
        trim(now);
        if (position > points.getFirst().position) points.clear();
        points.add(new Point(now, position));
        trim(now);
        return false;
    }

    private void trim(long now) {
        // N steps need N + 1 readings, including the baseline.
        while (points.size() > 41 || (points.size() > 4 && now - points.getFirst().at > 300_000)) {
            points.removeFirst();
        }
    }

    Reading reading(long now) {
        if (!running() || stopped != null) return null;
        trim(now);
        Point first = points.getFirst(), last = points.getLast();
        long gain = first.position - last.position;
        long elapsed = last.at - first.at;
        long idle = now - last.at;
        int steps = points.size() - 1;
        boolean stalled = idle * steps > 2 * elapsed;
        long span = elapsed + (stalled ? idle : 0);
        double speed = gain > 0 && span > 0 ? gain * 60_000.0 / span : 0;
        Long eta = null;
        if (steps >= 2 && now - first.at >= 20_000 && speed > 0) {
            double left = last.position * 60_000.0 / speed - (stalled ? 0 : idle);
            if (left <= 10_800_000) eta = Math.max(0, Math.round(left));
        }
        return new Reading(last.position, now - start.at, speed, eta);
    }

    Arrival update(long now, boolean skyblock) {
        if (!running()) return null;
        if (stopped == null ? now - lastSeen >= 120_000 : now - stopped >= 60_000) {
            forget();
            return null;
        }
        boolean lobby = restarted != null && restarted - stopped <= 30_000 && now - restarted >= 5_000;
        if (skyblock || lobby) {
            var arrival = new Arrival(start.position, now - start.at);
            forget();
            return arrival;
        }
        return null;
    }

    private void forget() {
        points.clear();
        start = null;
        stopped = restarted = null;
    }
}
