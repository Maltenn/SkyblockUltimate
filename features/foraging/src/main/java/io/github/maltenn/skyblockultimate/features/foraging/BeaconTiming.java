package io.github.maltenn.skyblockultimate.features.foraging;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.Collectors;

final class BeaconTiming {
    record Answer(Integer speed, String confidence, String direction) {}
    private static final Answer WAIT = new Answer(null, "timing", "");
    private final Map<Integer, Double> points;
    private final Row target = new Row();
    private final Row own = new Row();
    private Integer speed;

    BeaconTiming() {
        this(new TreeMap<>());
    }

    BeaconTiming(Map<Integer, Double> points) {
        this.points = points;
    }

    private static final class Row {
        final ArrayDeque<Long> intervals = new ArrayDeque<>();
        int slot = -1;
        Long moved;

        boolean sample(int next, long now, boolean paused) {
            if (paused) {
                moved = null;
                slot = -1;
                return false;
            }
            if (slot == next) return false;
            boolean movement = slot >= 0;
            slot = next;
            if (!movement) return false;
            if (moved != null && now > moved && now - moved <= 6000) {
                if (intervals.size() == 6) intervals.removeFirst();
                intervals.add(now - moved);
            }
            moved = now;
            return true;
        }

        double median() {
            var sorted = new ArrayList<>(intervals);
            Collections.sort(sorted);
            int n = sorted.size();
            return (sorted.get((n - 1) / 2) + sorted.get(n / 2)) / 2.0;
        }
    }

    boolean update(boolean yours, int slot, long now, boolean paused, Integer current) {
        if (!yours) return target.sample(slot, now, paused);
        if (!Objects.equals(current, speed)) {
            speed = current;
            own.intervals.clear();
            own.moved = null;
        }
        boolean moved = own.sample(slot, now, paused);
        if (moved && speed != null && !own.intervals.isEmpty()) points.put(speed, own.median());
        return moved;
    }

    Answer answer() {
        if (speed == null || target.intervals.size() < 2 || points.isEmpty()) return WAIT;
        double beat = target.median();
        if (points.size() == 1) {
            if (!points.containsKey(speed)) return WAIT;
            double ratio = beat / points.get(speed);
            if (ratio >= 0.9 && ratio <= 1.1) return new Answer(speed, "direction", "same");
            return new Answer(null, "direction", ratio < 1 ? "faster" : "slower");
        }
        Integer nearest = null;
        double delta = Double.MAX_VALUE;
        for (var point : points.entrySet()) {
            double difference = Math.abs(beat - point.getValue());
            if (difference == delta) nearest = null;
            if (difference < delta) {
                nearest = point.getKey();
                delta = difference;
            }
        }
        return nearest != null && delta <= points.get(nearest) * 0.15
                ? new Answer(nearest, "measured", "") : WAIT;
    }

    String saved() {
        return points.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue())
                .collect(Collectors.joining(","));
    }

    void restore(String saved) {
        for (String entry : saved.split(",")) {
            if (!entry.matches("[1-5]=[0-9]{1,4}(\\.[05])?")) continue;
            double ms = Double.parseDouble(entry.substring(2));
            if (ms > 0 && ms <= 6000) points.put(Integer.valueOf(entry.substring(0, 1)), ms);
        }
    }
}
