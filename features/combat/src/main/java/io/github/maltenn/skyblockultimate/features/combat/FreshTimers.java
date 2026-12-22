package io.github.maltenn.skyblockultimate.features.combat;

import java.util.*;

final class FreshTimers {
    record Active(String name, boolean self, long seconds) {}
    private record Timer(String name, boolean self, long start, long end) {}

    private final Map<String, Timer> timers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private long learned;

    long partyDuration(long fallback) {
        return learned > 0 ? learned : fallback;
    }

    boolean own(long seconds, long now) {
        learned = seconds;
        return recordStart("You", true, seconds, now, true);
    }

    boolean start(String name, boolean self, long seconds, long now) {
        return recordStart(name, self, seconds, now, false);
    }

    private boolean recordStart(String name, boolean self, long seconds, long now, boolean confirmed) {
        String key = self ? "" : name;
        Timer previous = timers.get(key);
        boolean duplicate = previous != null && previous.end > now && now - previous.start <= 2000;
        // A server line can correct a preceding callout without restarting the countdown.
        if (duplicate && !confirmed) return false;
        long start = duplicate ? previous.start : now;
        timers.put(key, new Timer(self ? "You" : name, self, start, start + seconds * 1000));
        return !duplicate;
    }

    List<Boolean> expire(long now) {
        List<Boolean> ended = new ArrayList<>();
        timers.values().removeIf(timer -> {
            if (timer.end > now) return false;
            ended.add(timer.self);
            return true;
        });
        return ended;
    }

    List<Active> active(long now) {
        return timers.values().stream().filter(t -> t.end > now)
                .sorted(Comparator.comparing(Timer::self).reversed().thenComparingLong(Timer::end))
                .map(t -> new Active(t.name, t.self, Math.ceilDiv(t.end - now, 1000L))).toList();
    }

    static String label(List<Active> active) {
        var label = new StringJoiner(" · ");
        for (var timer : active.subList(0, Math.min(3, active.size()))) {
            label.add(timer.name + " " + timer.seconds + "s");
        }
        if (active.size() > 3) label.add("+" + (active.size() - 3));
        return label.toString();
    }

    void endBuild() {
        timers.clear();
    }

    void clear() {
        endBuild();
        learned = 0;
    }
}
