package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Stream;

final class PlantSpots {
    record Spot(PlantKind kind, int x, int y, int z, OptionalInt count) {
        Vec3 corner() { return new Vec3(x, y, z); }
        Vec3 center() { return corner().add(.5, .5, .5); }
        /** From the centre of the block, without making it. */
        double distanceTo(Vec3 feet) {
            double dx = x + .5 - feet.x(), dy = y + .5 - feet.y(), dz = z + .5 - feet.z();
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
    }
    record Pick(PlantKind kind, OptionalInt amount) {}
    private record Pending(Spot original, long deadline) {}

    private final Set<PlantKind> watched;
    // Retain filtered rows so a settings change can immediately reveal them.
    private final Map<Vec3, Spot> known = new HashMap<>();
    /** Plants the player has had in sight further out than the scan reaches. */
    private Map<Vec3, Spot> far = Map.of();
    private Vec3 scanned;
    private int range, vertical;
    private final Map<Vec3, Pending> pending = new HashMap<>();
    private final List<Pick> confirmed = new ArrayList<>();
    private List<Spot> shown = List.of();
    private Set<PlantKind> enabled;
    private int minimum = 3;

    PlantSpots(Set<PlantKind> watched) {
        this.watched = watched;
        enabled = watched;
    }

    void filter(Set<PlantKind> kinds, int min) {
        enabled = kinds;
        minimum = min;
    }

    void scan(List<BlockSeen> rows, Function<Vec3, OptionalInt> counts, Vec3 feet,
              int range, int vertical, int min, long now) {
        minimum = min;
        scanned = feet;
        this.range = range;
        this.vertical = vertical;
        if (known.isEmpty() && rows.isEmpty()) return;
        var missing = new HashSet<Vec3>();
        for (var pos : known.keySet()) {
            if (inside(pos, feet, range, vertical)) missing.add(pos);
        }
        for (var row : rows) {
            if (row.holder() != BlockSeen.Holder.PLACED) continue;
            var kind = PlantKind.of(row.block());
            var pos = row.position();
            if (kind == null || !watched.contains(kind) || !inside(pos, feet, range, vertical)) continue;
            missing.remove(pos);
            update(pos, kind, kind == PlantKind.SEA_LUMIES ? counts.apply(pos) : OptionalInt.empty(), now);
        }
        for (var pos : missing) update(pos, null, OptionalInt.empty(), now);
    }

    void far(List<SightedBlock> blocks) {
        var next = new HashMap<Vec3, Spot>();
        for (var block : blocks) {
            var kind = PlantKind.of(block.block());
            Vec3 pos = block.position();
            if (kind != null && watched.contains(kind)) {
                next.put(pos, new Spot(kind, (int) pos.x(), (int) pos.y(), (int) pos.z(), block.count()));
            }
        }
        far = next;
    }

    /** The scan knows better about anything it reaches. */
    private boolean beyond(Spot spot) {
        return !known.containsKey(spot.corner()) && (scanned == null || !inside(spot.corner(), scanned, range, vertical));
    }

    private static boolean inside(Vec3 pos, Vec3 feet, int range, int vertical) {
        return Math.abs(pos.x() - Math.floor(feet.x())) <= range
                && Math.abs(pos.z() - Math.floor(feet.z())) <= range
                && Math.abs(pos.y() - Math.floor(feet.y())) <= vertical;
    }

    void changed(BlockChanged change) {
        var kind = PlantKind.of(change.to());
        if (kind != null && watched.contains(kind)) {
            update(change.position(), kind, OptionalInt.empty(), change.atMillis());
        } else {
            var from = PlantKind.of(change.from());
            if (from != null && watched.contains(from)) {
                update(change.position(), null, OptionalInt.empty(), change.atMillis());
            }
        }
    }

    private void update(Vec3 pos, PlantKind kind, OptionalInt count, long now) {
        var check = pending.get(pos);
        if (check != null && now <= check.deadline) {
            var before = check.original;
            boolean gone = kind != before.kind;
            int drop = before.count.orElse(0) - (gone ? 0 : count.orElse(4));
            if (gone || drop > 0) {
                confirmed.add(new Pick(before.kind, drop > 0 ? OptionalInt.of(drop) : OptionalInt.empty()));
                pending.remove(pos);
            }
        }
        if (kind == null) known.remove(pos);
        else known.put(pos, new Spot(kind, (int) pos.x(), (int) pos.y(), (int) pos.z(), count));
    }

    void touched(Vec3 pos, long now) {
        if (pending.containsKey(pos)) return;
        shown.stream().filter(s -> s.corner().distanceTo(pos) <= 1)
                .min(Comparator.comparingDouble(s -> s.corner().distanceTo(pos)))
                .ifPresent(s -> pending.putIfAbsent(s.corner(), new Pending(s, now + 2000)));
    }

    List<Pick> expire(long now) {
        if (pending.isEmpty() && confirmed.isEmpty()) return List.of();
        pending.values().removeIf(p -> now >= p.deadline);
        var result = List.copyOf(confirmed);
        confirmed.clear();
        return result;
    }

    List<Spot> visible(Vec3 feet, int memoryRange, int cap) {
        if (!known.isEmpty()) known.values().removeIf(s -> s.distanceTo(feet) > memoryRange);
        if (!pending.isEmpty()) pending.keySet().retainAll(known.keySet());
        if (known.isEmpty() && far.isEmpty()) {
            shown = List.of();
            return shown;
        }
        shown = Stream.concat(known.values().stream(), far.values().stream().filter(this::beyond))
                .filter(s -> enabled.contains(s.kind) && s.count.orElse(4) >= minimum)
                .filter(s -> pending.isEmpty() || !pending.containsKey(s.corner()))
                .sorted(Comparator.comparingDouble((Spot s) -> s.distanceTo(feet))
                        .thenComparingInt(Spot::x).thenComparingInt(Spot::y).thenComparingInt(Spot::z))
                .limit(cap).toList();
        return shown;
    }

    void clear() {
        known.clear();
        far = Map.of();
        scanned = null;
        pending.clear();
        confirmed.clear();
        shown = List.of();
    }
}
