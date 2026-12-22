package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;

final class SnakeChain {
    enum State {
        NEW("New", 0xC055D8F0), MOVING("Moving", 0xC0FFD35A), CALM("Calm", 0xC07BE87B);

        final String label;
        final int color;
        State(String label, int color) {
            this.label = label;
            this.color = color;
        }
    }

    record Cell(Vec3 point, String original) {}
    final List<Cell> cells = new ArrayList<>();
    private final List<Long> gaps = new ArrayList<>();
    long lastMove, threshold = 250, missingSince = -1;
    int broken, revision, clearedBlocks;
    boolean seenOnly;
    State state = State.NEW;
    /** A block of it has no air on any side. State named in SkyHanni LivingCaveSnake.kt. */
    boolean enclosed;
    /** Where the tail was before it last went, and when. */
    Vec3 oldTail;
    long tailMoved;

    static final int NO_AIR = 0xC0E0525F;

    boolean calm() { return state == State.CALM && !enclosed; }
    String label() { return enclosed ? "Not touching air" : state.label; }
    int color() { return enclosed ? NO_AIR : state.color; }

    SnakeChain(Vec3 p, String original, long now) {
        cells.add(new Cell(p, original));
        seenOnly = original == null;
        lastMove = now;
    }

    Vec3 head() { return cells.getFirst().point(); }
    Vec3 tail() { return cells.getLast().point(); }
    int size() { return cells.size(); }
    long elapsed(long now) { return Math.max(0, now - lastMove - threshold); }

    boolean settle(long now) {
        if (state != State.MOVING || elapsed(now) == 0) return false;
        state = State.CALM;
        return true;
    }

    long move(Vec3 p, String original, long now) {
        settle(now);
        long calm = state == State.CALM ? elapsed(now) : 0;
        // Time waiting for the first observed step and pauses are not crawl speed.
        if (!seenOnly && calm == 0 && now > lastMove) {
            SnakeTiming.append(gaps, now - lastMove);
            if (gaps.size() >= 4) threshold = Math.max(250, Math.round(2.5 * SnakeTiming.median(gaps)));
        }
        cells.addFirst(new Cell(p, original));
        // A crawl sheds its tail too. Count only the final run of removals for a clear.
        clearedBlocks = 0;
        revision++;
        seenOnly = false;
        state = State.MOVING;
        lastMove = now;
        missingSince = -1;
        return calm;
    }

    boolean valid() {
        if (size() > 64) return false;
        for (int i = 1; i < size(); i++)
            if (cells.get(i - 1).point.distanceTo(cells.get(i).point) > 3) return false;
        return true;
    }

    static double distance(Vec3 p, Vec3 feet) {
        double x = p.x() + .5 - feet.x(), y = p.y() + .5 - feet.y(), z = p.z() + .5 - feet.z();
        return Math.sqrt(x * x + y * y + z * z);
    }
}
