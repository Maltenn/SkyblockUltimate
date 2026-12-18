package io.github.maltenn.skyblockultimate.features.combat;

import java.util.*;

final class BroodTimes {
    record Bounds(long min, long max) {}

    private final Map<BroodStage, Deque<Long>> samples = new EnumMap<>(BroodStage.class);
    private final Deque<Long> cycles = new ArrayDeque<>();
    private boolean learning = true;

    void learn(boolean enabled) { learning = enabled; }

    private static void append(Deque<Long> queue, long seconds) {
        if (queue.size() == 10) queue.removeFirst();
        queue.addLast(seconds);
    }

    void record(BroodStage stage, long seconds) {
        if (learning && stage != BroodStage.ALIVE && seconds >= 5 && seconds <= 900) {
            append(samples.computeIfAbsent(stage, ignored -> new ArrayDeque<>()), seconds);
        }
    }

    void recordCycle(long seconds) {
        if (learning && seconds >= 5 && seconds <= 900) append(cycles, seconds);
    }

    Optional<Long> cycle() {
        return cycles.isEmpty() ? Optional.empty()
                : Optional.of(Math.round(cycles.stream().mapToLong(Long::longValue).average().orElseThrow()));
    }

    boolean learned(BroodStage stage) { return learning && samples.containsKey(stage) && samples.get(stage).size() >= 2; }
    long learnedStages() { return samples.keySet().stream().filter(this::learned).count(); }
    int count() { return samples.values().stream().mapToInt(Deque::size).sum(); }

    Optional<Bounds> bounds(BroodStage stage) {
        if (!learned(stage)) return Optional.empty();
        var data = samples.get(stage);
        return Optional.of(new Bounds(Collections.min(data) - 3, Collections.max(data) + 3));
    }

    String encode() {
        var result = new StringJoiner(",");
        samples.forEach((stage, data) -> data.forEach(s -> result.add(stage.id() + "=" + s)));
        cycles.forEach(s -> result.add("cycle=" + s));
        return result.toString();
    }

    static BroodTimes decode(String label) {
        var result = new BroodTimes();
        if (label == null || label.isEmpty()) return result;
        try {
            for (String item : label.split(",", -1)) {
                int split = item.indexOf('=');
                String key = item.substring(0, split);
                long seconds = Long.parseLong(item.substring(split + 1));
                if (seconds < 5 || seconds > 900) return new BroodTimes();
                if (key.equals("cycle")) result.recordCycle(seconds);
                else {
                    var stage = BroodStage.of(key).orElseThrow();
                    if (stage == BroodStage.ALIVE) return new BroodTimes();
                    result.record(stage, seconds);
                }
            }
            return result;
        } catch (IllegalArgumentException | IndexOutOfBoundsException | NoSuchElementException badLabel) {
            return new BroodTimes();
        }
    }
}
