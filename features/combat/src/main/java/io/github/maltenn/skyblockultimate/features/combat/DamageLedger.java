package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.features.combat.DamageSplash.Splash;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.OptionalLong;

final class DamageLedger {
    private record Hit(Instant time, Splash splash) {}

    private final LinkedHashMap<Integer, Instant> seen = new LinkedHashMap<>();
    private final ArrayDeque<Hit> window = new ArrayDeque<>();
    private Instant first;
    private long total;
    private long biggest = -1;
    private long last = -1;
    private long crits;
    private double sum;

    void clearWindow() {
        seen.clear();
        window.clear();
        first = null;
        last = -1;
        crits = 0;
        sum = 0;
    }

    void begin(Instant now) {
        last = -1;
        Instant cutoff = now.minusSeconds(10);
        seen.values().removeIf(time -> !time.isAfter(cutoff));
        Instant start = now.minusSeconds(5);
        while (!window.isEmpty() && !window.getFirst().time.isAfter(start)) {
            removeOldest();
        }
        if (window.isEmpty()) {
            first = null;
            sum = 0;
        }
    }

    private void removeOldest() {
        Splash old = window.removeFirst().splash;
        sum -= old.amount();
        if (old.crit()) {
            crits--;
        }
    }

    boolean count(int id, Splash splash, double distance, long range, Instant now) {
        if (seen.put(id, now) != null) {
            return false;
        }
        if (seen.size() > 16384) {
            seen.pollFirstEntry();
        }
        if (distance > range) {
            return false;
        }
        if (first == null) {
            first = now;
        }
        if (window.size() == 16384) {
            removeOldest();
        }
        window.addLast(new Hit(now, splash));
        sum += splash.amount();
        if (splash.crit()) {
            crits++;
        }
        total = add(total, splash.amount());
        biggest = Math.max(biggest, splash.amount());
        last = Math.max(last, splash.amount());
        return true;
    }

    static long add(long a, long b) {
        return Long.MAX_VALUE - a < b ? Long.MAX_VALUE : a + b;
    }

    OptionalLong dps(Instant now) {
        if (first == null) {
            return OptionalLong.empty();
        }
        double seconds = Duration.between(first, now).toMillis() / 1000.0;
        return OptionalLong.of(Math.round(sum / (seconds >= 1 && seconds < 5 ? seconds : 5)));
    }

    OptionalLong critPercent() {
        return hits() < 5 ? OptionalLong.empty() : OptionalLong.of(Math.round(100.0 * crits / hits()));
    }

    long hits() { return window.size(); }
    long biggest() { return biggest; }
    long last() { return last; }
    long total() { return total; }
}
