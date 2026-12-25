package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.render.SmoothSwaps.Curve;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;

/** One screen's predicted transfers, in menu coordinates. A stack replacement contributes
 * a negative change for the old kind and a positive one for the new kind. */
public final class MoveBook<T> {
    public static final int LIMIT = 128;
    public record Point(float x, float y) {}
    public record Change<T>(int slot, Point at, T kind, int delta, int remaining) {}
    public record Move<T>(Point from, Change<T> target, long start, int duration, Curve curve) {
        public Point position(long now) {
            float weight = 1 - curve.at((now - start) / (float) duration);
            Point end = target.at;
            return new Point(end.x + (from.x - end.x) * weight, end.y + (from.y - end.y) * weight);
        }
    }

    private final BiPredicate<T, T> same;
    private final Map<Integer, Move<T>> moves = new HashMap<>();

    public MoveBook(BiPredicate<T, T> same) {
        this.same = same;
    }

    public Move<T> at(int slot) { return moves.get(slot); }
    public int size() { return moves.size(); }
    public void clear() { moves.clear(); }

    public void expire(long now) {
        moves.values().removeIf(move -> now - move.start >= move.duration);
    }

    public void transfer(List<Change<T>> changes, long now, int duration) {
        transfer(changes, now, duration, Curve.GLIDE);
    }

    public void transfer(List<Change<T>> changes, long now, int duration, Curve curve) {
        expire(now);
        // Resolve both halves of a swap against the same pre-click positions.
        List<Move<T>> next = new ArrayList<>();
        for (Change<T> gain : changes) {
            if (gain.delta <= 0) continue;
            Change<T> source = null;
            int balance = 0;
            for (Change<T> other : changes) {
                if (!same.test(gain.kind, other.kind)) continue;
                balance += other.delta;
                if (other.delta < 0) {
                    if (source != null) {
                        source = null;
                        break;
                    }
                    source = other;
                }
            }
            if (source == null || balance != 0 || source.slot == gain.slot) continue;
            Point from = source.at;
            Move<T> old = at(source.slot);
            if (old != null && same.test(old.target.kind, gain.kind)) {
                // A split from a still-merging stack has no unique visual origin.
                if (old.target.remaining != old.target.delta || old.target.remaining != source.remaining - source.delta)
                    continue;
                from = old.position(now);
            }
            next.add(new Move<>(from, gain, now, duration, curve));
        }
        for (var change : changes) moves.remove(change.slot);
        if (moves.size() + next.size() <= LIMIT) {
            for (var move : next) moves.put(move.target.slot, move);
        }
    }
}
