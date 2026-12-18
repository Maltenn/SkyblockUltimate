package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;

final class MirrorRun {
    static final int LIMIT = 200;
    static final int MIN = 6;
    private final List<MirrorPoint> points = new ArrayList<>();
    private MirrorRoom room;
    private long started, sinceReset, elapsed, falls;

    void start(MirrorRoom room, MirrorPoint start, long millis) {
        awaitStart(room, millis);
        landing(start);
    }

    void awaitStart(MirrorRoom room, long millis) {
        this.room = room;
        started = sinceReset = millis;
        falls = elapsed = 0;
        points.clear();
    }

    MirrorRoom room() { return room; }
    List<MirrorPoint> points() { return List.copyOf(points); }
    int size() { return points.size(); }
    long falls() { return falls; }
    long seconds() { return elapsed / 1000; }
    long update(long now) { return elapsed = Math.max(0, now - started); }

    void landing(MirrorPoint point) {
        if (points.size() < LIMIT && (points.isEmpty() || !point.equals(points.getLast()))) points.add(point);
    }

    void fall(long now) {
        update(now);
        sinceReset = now;
        falls++;
        if (!points.isEmpty()) points.subList(1, points.size()).clear();
    }

    void restart(MirrorPoint start, long now) {
        if (points.isEmpty()) started = now;
        points.clear();
        landing(start);
        sinceReset = now;
        update(now);
    }

    boolean clean(long now, Vec3 feet) {
        if (points.size() < MIN || now - sinceReset < 5000) return false;
        for (var p : points)
            if (Math.hypot(feet.x() - p.x() - .5, feet.z() - p.z() - .5) <= 8) return false;
        return true;
    }
}
