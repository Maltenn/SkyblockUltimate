package io.github.maltenn.skyblockultimate.features.combat;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;

final class HeadWaves {
    sealed interface Event permits WaveStarted, HeadGone, WaveCleared {}
    record WaveStarted(int count) implements Event {}
    record HeadGone(int id, double age, boolean broken, int countLeft) implements Event {}
    record WaveCleared(double seconds, int heads, int broken) implements Event {}

    private static final class Head {
        final int id;
        final long first;
        double distance;
        boolean seen;
        long lookingSince = -1;
        long held;
        long lastQualified = -1;

        Head(int id, long now) {
            this.id = id;
            first = now;
        }
    }

    // Typically one to five entries. Linear lookup avoids boxing entity ids on every sample.
    private final List<Head> live = new ArrayList<>();
    private long started = -1;
    private long emptySince = -1;
    private int heads, broken;
    private long required = 500;

    void gazeTenths(long tenths) {
        if (required != tenths * 100) interruptGaze();
        required = tenths * 100;
    }

    boolean hasHeads() {
        return !live.isEmpty();
    }

    void interruptGaze() {
        for (Head head : live) {
            head.lookingSince = head.lastQualified = -1;
            head.held = 0;
        }
    }

    void reset() {
        live.clear();
        started = emptySince = -1;
        heads = broken = 0;
    }

    List<Event> update(List<SkullWatch.Skull> skulls, OptionalInt targetId, boolean onTarget, long now) {
        List<Event> events = null;
        if (emptySince >= 0 && now - emptySince >= 1000) {
            events = new ArrayList<>();
            events.add(new WaveCleared(seconds(emptySince), heads, broken));
            reset();
        }
        if (!skulls.isEmpty()) {
            emptySince = -1;
            if (started < 0) {
                started = now;
                if (events == null) events = new ArrayList<>();
                events.add(new WaveStarted(skulls.size()));
            }
        } else if (started >= 0 && emptySince < 0) {
            emptySince = now;
        }
        for (int i = 0; i < skulls.size(); i++) {
            var skull = skulls.get(i);
            Head head = find(skull.id());
            if (head == null) {
                head = new Head(skull.id(), now);
                live.add(head);
                heads++;
            }
            head.distance = skull.distance();
            head.seen = true;
            if (onTarget && targetId.isPresent() && targetId.getAsInt() == head.id) {
                if (head.lookingSince < 0) head.lookingSince = now;
                head.held = now - head.lookingSince;
                if (head.held >= required - 150) head.lastQualified = now;
            } else {
                head.lookingSince = -1;
                head.held = 0;
            }
        }
        for (int i = live.size() - 1; i >= 0; i--) {
            Head head = live.get(i);
            if (head.seen) {
                head.seen = false;
                continue;
            }
            live.remove(i);
            if (head.distance > 18) {
                heads--;
                continue;
            }
            boolean mine = head.lastQualified >= 0 && now - head.lastQualified <= 1000;
            if (mine) broken++;
            if (events == null) events = new ArrayList<>();
            events.add(new HeadGone(head.id, (now - head.first) / 1000.0, mine, skulls.size()));
        }
        return events == null ? List.of() : events;
    }

    private Head find(int id) {
        for (int i = 0; i < live.size(); i++) {
            if (live.get(i).id == id) return live.get(i);
        }
        return null;
    }

    double seconds(long now) {
        return started < 0 ? 0 : (now - started) / 1000.0;
    }

    double oldestAge(long now) {
        return live.isEmpty() ? 0 : (now - live.getFirst().first) / 1000.0;
    }

    double age(int id, long now) {
        Head head = find(id);
        return head == null ? 0 : (now - head.first) / 1000.0;
    }

    double gaze(int id) {
        Head head = find(id);
        return head == null ? 0 : Math.min(1, (double) head.held / required);
    }
}
