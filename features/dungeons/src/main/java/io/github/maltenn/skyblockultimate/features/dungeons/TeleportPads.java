package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

final class TeleportPads {
    static final Set<String> PADS = Set.of("minecraft:end_portal_frame");
    static final int HORIZONTAL = 32;
    static final int VERTICAL = 4;
    private static final int MIN_PADS = 6;
    private static final int MAX_RADIUS = 20;

    record Pad(int x, int y, int z) {
        Vec3 top() {
            return new Vec3(x + .5, y + .8125, z + .5);
        }
    }

    static Set<Pad> snapshot(List<BlockSeen> blocks) {
        var pads = new HashSet<Pad>();
        for (var block : blocks) {
            if (block.holder() != BlockSeen.Holder.PLACED || !PADS.contains(block.block())) continue;
            var p = block.position();
            pads.add(new Pad((int) p.x(), (int) p.y(), (int) p.z()));
        }
        return Set.copyOf(pads);
    }

    private static Vec3 centroid(Collection<Pad> pads) {
        double x = 0, y = 0, z = 0;
        for (Pad p : pads) {
            x += p.x;
            y += p.y;
            z += p.z;
        }
        int n = Math.max(1, pads.size());
        return new Vec3(x / n + .5, y / n + .8125, z / n + .5);
    }

    static Layout read(Set<Pad> pads) {
        var mean = centroid(pads);
        var local = pads.stream().filter(p -> p.top().distanceTo(mean) <= MAX_RADIUS).toList();
        var middle = centroid(local);
        var sorted = local.stream().sorted(Comparator.comparingDouble((Pad p) -> p.top().distanceTo(middle))
                .thenComparingInt(Pad::x).thenComparingInt(Pad::z).thenComparingInt(Pad::y)).toList();
        return new Layout(sorted, Set.copyOf(sorted.subList(0, Math.min(2, sorted.size()))));
    }

    record Layout(List<Pad> pads, Set<Pad> centre) {
        Layout {
            pads = List.copyOf(pads);
            centre = Set.copyOf(centre);
        }

        boolean reading() {
            return pads.size() < MIN_PADS;
        }

        Optional<Pad> under(Vec3 feet) {
            Pad best = null;
            double min = Double.POSITIVE_INFINITY;
            for (Pad pad : pads) {
                double dy = feet.y() - pad.y;
                double dx = feet.x() - pad.x - .5, dz = feet.z() - pad.z - .5;
                double r2 = dx * dx + dz * dz;
                if (dy >= 0 && dy <= 1.6 && r2 <= 1 && r2 < min) {
                    min = r2;
                    best = pad;
                }
            }
            return Optional.ofNullable(best);
        }

        Optional<Pad> near(Vec3 point, double max) {
            return pads.stream().filter(p -> p.top().distanceTo(point) <= max)
                    .min(Comparator.comparingDouble(p -> p.top().distanceTo(point)));
        }
    }
}
