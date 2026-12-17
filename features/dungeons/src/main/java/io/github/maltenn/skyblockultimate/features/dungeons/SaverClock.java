package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.*;

final class SaverClock {
    private static final class Timer {
        long base, window, lore, cap, start, count;
        boolean pending;

        Timer(Saver saver) {
            base = saver.cooldown * 1000L;
            window = saver.window * 1000L;
        }
    }

    private final Map<Saver, Timer> timers = new EnumMap<>(Saver.class);
    private int reduction;
    private boolean learn = true;

    SaverClock() {
        for (Saver saver : Saver.values()) timers.put(saver, new Timer(saver));
    }

    void configure(Saver saver, long seconds, double window) {
        Timer t = timers.get(saver);
        if (t == null) return;
        t.base = seconds * 1000;
        t.window = Math.round(window * 1000);
    }

    void modifiers(String island, int percent, boolean learn) {
        reduction = "dungeon".equals(island) ? percent : 0;
        this.learn = learn;
    }

    void learnLore(Saver saver, long seconds) {
        Timer t = timers.get(saver);
        if (t != null && seconds > 0) t.lore = seconds * 1000;
    }

    private long estimate(Timer t) {
        return (t.lore > 0 ? t.lore : t.base) * (100 - reduction) / 100;
    }

    boolean learned(Saver saver) {
        Timer t = timers.get(saver);
        return t != null && learn && t.cap > 0 && t.cap <= estimate(t);
    }

    boolean estimated(Saver saver) {
        Timer t = timers.get(saver);
        return t != null && t.lore == 0 && !learned(saver);
    }

    long cooldownMillis(Saver saver) {
        Timer t = timers.get(saver);
        if (t == null) return 0;
        return learned(saver) ? t.cap : estimate(t);
    }

    /** Returns true only on a newly shortened estimate. */
    boolean proc(Saver saver, long now) {
        Timer t = timers.get(saver);
        if (t == null) return false;
        boolean shortened = false;
        if (learn && now > t.start && !ready(saver, now)) {
            long gap = Math.max(1, (now - t.start) / 1000) * 1000;
            if (gap < cooldownMillis(saver)) {
                t.cap = gap;
                shortened = true;
            }
        }
        t.start = now;
        t.count++;
        t.pending = true;
        return shortened;
    }

    long invincibleLeft(Saver saver, long now) {
        Timer t = timers.get(saver);
        return t == null || t.count == 0 ? 0 : Math.max(0, t.window - (now - t.start));
    }

    long cooldownLeft(Saver saver, long now) {
        Timer t = timers.get(saver);
        return t == null || !t.pending ? 0 : Math.max(0, cooldownMillis(saver) - (now - t.start));
    }

    boolean ready(Saver saver, long now) {
        return cooldownLeft(saver, now) == 0;
    }

    float fill(Saver saver, long now) {
        return ready(saver, now) ? 1 : Math.max(0, 1 - (float) cooldownLeft(saver, now) / cooldownMillis(saver));
    }

    Set<Saver> readyEdges(long now) {
        var result = EnumSet.noneOf(Saver.class);
        timers.forEach((saver, t) -> {
            if (t.pending && ready(saver, now)) {
                result.add(saver);
                t.pending = false;
            }
        });
        return result;
    }

    long procCount(Saver saver) {
        Timer t = timers.get(saver);
        return t == null ? 0 : t.count;
    }

    void clear() {
        for (Timer t : timers.values()) {
            t.lore = t.cap = t.count = 0;
            t.pending = false;
        }
    }
}
