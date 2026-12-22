package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntFunction;

final class AtomScan {
    private AtomScan() {}

    record Atom(int id, AtomKind kind, Vec3 feet, List<Box> boxes, double distance) {
        Vec3 center() { return boxes.getFirst().center(); }
    }

    record Pair(Atom first, Atom second, double gap) {
        boolean sameAs(Pair other) {
            return other != null && first.kind == other.first.kind
                    && first.id == other.first.id && second.id == other.second.id;
        }
    }

    static List<Atom> scan(List<HeadStand> heads, IntFunction<Optional<Box>> boxes, Vec3 player,
                           Set<AtomKind> selected) {
        var pending = new ArrayList<HeadStand>();
        for (var head : heads) {
            var kind = AtomKind.of(head.texture());
            if (kind != null && selected.contains(kind)) pending.add(head);
        }
        if (pending.isEmpty()) return List.of();
        pending.sort(Comparator.comparingInt(HeadStand::id));
        var result = new ArrayList<Atom>();
        while (!pending.isEmpty()) {
            // Flood from the lowest id. Keep that anchor even as the player moves.
            var anchor = pending.removeFirst();
            var group = new ArrayList<HeadStand>();
            group.add(anchor);
            var parts = new ArrayList<Box>();
            double nearest = Double.POSITIVE_INFINITY;
            for (int i = 0; i < group.size(); i++) {
                var head = group.get(i);
                nearest = Math.min(nearest, head.position().distanceTo(player));
                parts.add(boxes.apply(head.id()).orElseGet(() -> Box.around(head.position(), .5, 1.975)));
                for (var it = pending.iterator(); it.hasNext();) {
                    var candidate = it.next();
                    if (candidate.texture().equals(head.texture())
                            && candidate.position().distanceTo(head.position()) <= 1) {
                        group.add(candidate);
                        it.remove();
                    }
                }
            }
            result.add(new Atom(anchor.id(), AtomKind.of(anchor.texture()), anchor.position(), List.copyOf(parts), nearest));
        }
        result.sort(Comparator.comparingDouble(Atom::distance));
        return List.copyOf(result.subList(0, Math.min(24, result.size())));
    }

    static Pair pair(List<Atom> atoms, Pair previous) {
        Pair best = null;
        Pair current = null;
        for (int i = 0; i < atoms.size(); i++) {
            var a = atoms.get(i);
            if (a.kind.next() == null) continue;
            for (int j = i + 1; j < atoms.size(); j++) {
                var b = atoms.get(j);
                if (a.kind != b.kind) continue;
                double gap = a.feet.distanceTo(b.feet);
                if (gap <= 1 || gap > 12) continue;
                var candidate = a.id < b.id ? new Pair(a, b, gap) : new Pair(b, a, gap);
                if (candidate.sameAs(previous)) current = candidate;
                if (best == null || gap < best.gap) best = candidate;
            }
        }
        return current != null && current.gap < best.gap + 1 ? current : best;
    }
}
