package io.github.maltenn.skyblockultimate.features.mining;

import java.util.OptionalLong;

final class ScrapClock {
    record Visit(long seconds, int scraps, OptionalLong firstScrapSeconds, boolean buffed) {}
    record Found(int index, OptionalLong secondsSinceEntry) {}

    private long entered;
    private boolean active;
    private boolean buffed;
    private int scraps;
    private OptionalLong first = OptionalLong.empty();

    void enter(long nowMs) {
        entered = nowMs;
        active = true;
        clearFinds();
    }

    void clearFinds() {
        buffed = false;
        scraps = 0;
        first = OptionalLong.empty();
    }

    Visit leave(long nowMs) {
        Visit visit = new Visit(elapsed(nowMs), scraps, first, buffed);
        active = false;
        clearFinds();
        return visit;
    }

    Found scrap(long nowMs) {
        OptionalLong time = active ? OptionalLong.of(elapsed(nowMs)) : OptionalLong.empty();
        if (++scraps == 1) first = time;
        return new Found(scraps, time);
    }

    long elapsed(long nowMs) {
        return active ? Math.max(0, nowMs - entered) / 1000 : 0;
    }

    boolean inShaft() {
        return active;
    }

    boolean buffed() {
        return buffed;
    }

    void markBuffed() {
        buffed = true;
    }
}
