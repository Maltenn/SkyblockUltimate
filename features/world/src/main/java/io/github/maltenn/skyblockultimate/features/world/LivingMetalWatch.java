package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.BlockChanged;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class LivingMetalWatch {
    static final String LAPIS = "minecraft:lapis_ore";
    static final int PAIR_MILLIS = 1500, MAX_MOVES = 6;
    static final double HOP_DISTANCE = 2.0;

    record Move(Vec3 from, Vec3 to, long started) {
        long age(long now) { return now - started; }
    }

    private final Map<Vec3, Long> lost = new LinkedHashMap<>();
    private final Map<Vec3, Long> found = new LinkedHashMap<>();
    private final List<Move> moves = new ArrayList<>();

    Move change(BlockChanged event, Vec3 feet, long range) {
        boolean loss = LAPIS.equals(event.from());
        if (!loss && !LAPIS.equals(event.to())) return null;
        long now = event.atMillis();
        prune(now);
        Vec3 at = event.position();
        if (loss) moves.removeIf(move -> move.to.equals(at));
        var partners = loss ? found : lost;
        partners.remove(at); // A reversal at the same position cannot be a hop.
        if (feet == null || distance(at, feet) > range + (loss ? HOP_DISTANCE : 0)) return null;
        Vec3 other = partners.keySet().stream()
                .filter(p -> p.distanceTo(at) <= HOP_DISTANCE && (!loss || distance(p, feet) <= range))
                .min(Comparator.comparingDouble(at::distanceTo)).orElse(null);
        if (other == null) {
            (loss ? lost : found).put(at, now);
            return null;
        }
        partners.remove(other);
        Move move = loss ? new Move(at, other, now) : new Move(other, at, now);
        if (moves.size() == MAX_MOVES) moves.removeFirst();
        moves.add(move);
        return move;
    }

    static double distance(Vec3 corner, Vec3 feet) {
        return corner.add(.5, .5, .5).distanceTo(feet);
    }

    private void prune(long now) {
        lost.values().removeIf(t -> now - t > PAIR_MILLIS);
        found.values().removeIf(t -> now - t > PAIR_MILLIS);
    }

    List<Move> active(long now, long seconds, Vec3 feet, long range) {
        prune(now);
        moves.removeIf(move -> move.age(now) >= seconds * 1000);
        return moves.stream().filter(m -> distance(m.to, feet) <= range).toList();
    }

    boolean empty() { return lost.isEmpty() && found.isEmpty() && moves.isEmpty(); }
}
