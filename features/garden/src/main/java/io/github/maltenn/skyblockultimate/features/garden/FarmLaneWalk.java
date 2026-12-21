package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.garden.FarmLaneBook.Axis;
import io.github.maltenn.skyblockultimate.features.garden.FarmLaneBook.End;

final class FarmLaneWalk {
    static final double REVERSAL = 1.5;
    static final double TELEPORT = 12;
    private static final int MIN_BREAKS = 5;
    private final Vec3[] positions = new Vec3[10];
    private final long[] times = new long[10];
    private int size;
    private int head;
    private Axis axis;
    private int sign;
    private Vec3 start;
    private Vec3 extreme;
    private long extremeTime;
    private int breaks;
    private long passes;
    private boolean checkedEntry;
    private boolean armed;
    private boolean alerted;
    private FarmLaneBook.Farm farm;

    record View(Axis axis, int sign, long passes, Double target, Long length, Long blocks,
                Double seconds, boolean soon, boolean ending) {
        String heading() { return axis == null ? null : axis.heading(sign); }
        String next() { return axis.heading(-sign); }
        String state() { return ending ? "ending" : blocks == null ? "learning" : "farming"; }
    }

    record Sample(End end, String reason, Long learnedLength, View view) {}

    private int back(int n) { return (head + positions.length - n) % positions.length; }

    private void push(Vec3 p, long time) {
        head = back(-1);
        positions[head] = p;
        times[head] = time;
        size = Math.min(size + 1, positions.length);
    }

    private void begin(Vec3 p, long time, Axis direction, int heading) {
        size = 0;
        axis = direction;
        sign = heading;
        start = extreme = p;
        extremeTime = time;
        farm = null;
        breaks = 0;
        checkedEntry = armed = alerted = false;
    }

    Sample sample(FarmLaneBook book, String crop, Vec3 p, long time, int hits, long minimum, long window) {
        End end = null;
        String reason = null;
        Long learnedLength = null;
        if (size == 0) begin(p, time, null, 0);
        Vec3 last = positions[head];
        boolean jump = size > 0 && last.distanceTo(p) > TELEPORT;
        boolean turn = axis != null && (axis.along(extreme) - axis.along(p)) * sign >= REVERSAL;
        breaks += hits;
        if (jump || turn) {
            if (axis != null && walked() >= minimum && breaks >= MIN_BREAKS) {
                end = new End(axis, sign, start, jump ? last : extreme, time);
                reason = jump ? "teleport" : "turn";
                var update = book.record(crop, end);
                if (update.learned()) learnedLength = update.farm().length();
                passes++;
            }
            if (jump) begin(p, time, null, 0);
            else {
                // Start on the new row so the sideways step cannot become its heading.
                Vec3 corner = axis == Axis.X ? new Vec3(extreme.x(), p.y(), p.z())
                        : new Vec3(p.x(), p.y(), extreme.z());
                begin(corner, extremeTime, axis, -sign);
                push(start, extremeTime);
            }
        }
        push(p, time);
        Vec3 first = positions[back(size - 1)];
        double dx = Math.abs(p.x() - first.x());
        double dz = Math.abs(p.z() - first.z());
        Axis travel = dx >= 2 && dx >= 2 * dz ? Axis.X : dz >= 2 && dz >= 2 * dx ? Axis.Z : null;
        if (travel != null && axis != travel) {
            if (axis != null) {
                begin(first, times[back(size - 1)], travel, 0);
                push(first, extremeTime);
                push(p, time);
                breaks = hits;
            }
            axis = travel;
            sign = axis.along(p) > axis.along(first) ? 1 : -1;
        }
        if (axis != null) {
            if ((axis.along(p) - axis.along(extreme)) * sign > 0) {
                extreme = p;
                extremeTime = time;
            }
            if (farm == null) farm = book.match(crop, axis, start);
            if (farm == null) farm = book.match(crop, axis, p);
        }
        return new Sample(end, reason, learnedLength, view(p, minimum, window));
    }

    private double walked() { return (axis.along(extreme) - axis.along(start)) * sign; }

    double speed() {
        if (axis == null || size < 2) return 0;
        int index = back(Math.min(5, size - 1));
        long elapsed = times[head] - times[index];
        if (elapsed <= 0) return 0;
        double progress = sign * (axis.along(positions[head]) - axis.along(positions[index]));
        return Math.max(0, progress * 1000 / elapsed);
    }

    private View view(Vec3 p, long minimum, long window) {
        Double target = farm == null ? null : farm.end(sign);
        Long length = farm == null ? null : farm.length();
        if (target == null) return new View(axis, sign, passes, null, length, null, null, false, false);
        double distance = Math.max(0, sign * (target - axis.along(p)));
        double speed = speed();
        Double seconds = speed < 1 ? null : distance / speed;
        // Decide once. Slowing down and resuming cannot re-arm a late entry.
        if (!checkedEntry && seconds != null) {
            checkedEntry = true;
            armed = seconds > window;
        }
        boolean soon = armed && !alerted && walked() >= minimum && breaks >= MIN_BREAKS
                && seconds != null && seconds > 0 && seconds <= window;
        alerted |= soon;
        return new View(axis, sign, passes, target, length, (long) Math.ceil(distance), seconds, soon, alerted);
    }
}
