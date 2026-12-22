package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Collections;

final class KillZone {
    private final Vec3[] history = new Vec3[8];
    private final long[] times = new long[history.length];
    private int cursor;
    private final ArrayList<Long> gaps = new ArrayList<>();
    private long last, deadline;
    private boolean urgent;
    boolean active, first, sound;
    Vec3 arena;

    void sample(long now, Vec3 feet) {
        times[cursor] = now;
        history[cursor] = feet;
        cursor = (cursor + 1) % history.length;
    }

    void line(int marks, long now) {
        expire(now);
        first = !active;
        if (first) {
            active = true;
            urgent = false;
            gaps.clear();
            for (int i = 0; i < history.length; i++) {
                int index = (cursor + i) % history.length;
                long age = now - times[index];
                if (age >= 1000 && age <= 1300) arena = history[index];
            }
        } else {
            gaps.add(now - last);
            Collections.sort(gaps);
        }
        int n = gaps.size();
        long median = n == 0 ? 250 : (gaps.get((n - 1) / 2) + gaps.get(n / 2)) / 2;
        last = now;
        deadline = now + Math.max(0, 12 - marks) * Math.clamp(median, 150, 500);
        sound = first || (!urgent && left(now) < 1000);
        urgent |= left(now) < 1000;
    }

    long left(long now) { return Math.max(0, deadline - now); }

    void expire(long now) {
        if (active && now - last >= 1500) {
            active = false;
            arena = null;
        }
    }
}
