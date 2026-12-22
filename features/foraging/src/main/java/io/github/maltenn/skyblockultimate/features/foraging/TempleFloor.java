package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.TempleSpots.*;

import io.github.maltenn.skyblockultimate.api.world.BlockSeen;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

/** Only a complete connected component can replace the last solution. */
record TempleFloor(Map<Vec3, String> patch, boolean complete, Map<String, Integer> counts,
                   List<String> order, Set<String> ties, long other) {
    static boolean covers(Vec3 feet, int reach, Vec3 point) {
        return Math.abs(Math.floor(feet.y()) - point.y()) <= VERTICAL
                && Math.abs(Math.floor(feet.x()) - point.x()) <= reach
                && Math.abs(Math.floor(feet.z()) - point.z()) <= reach;
    }

    static TempleFloor read(List<BlockSeen> blocks, Vec3 feet, int reach, TempleFloor previous) {
        Map<Vec3, String> glass = new HashMap<>();
        for (var block : blocks) {
            var p = block.position();
            if (block.holder() != BlockSeen.Holder.PLACED || p.y() != FLOOR.y() || !covers(feet, reach, p)) continue;
            String colour = GLASS.get(block.block());
            if (colour != null) glass.put(p, colour);
        }

        Map<Vec3, String> patch = new HashMap<>();
        var pending = new ArrayDeque<Vec3>();
        pending.add(FLOOR);
        boolean inside = true;
        while (!pending.isEmpty()) {
            var p = pending.remove();
            String colour = glass.remove(p);
            if (colour == null) continue;
            patch.put(p, colour);
            inside &= covers(feet, reach - 2, p);
            pending.add(p.add(1, 0, 0));
            pending.add(p.add(-1, 0, 0));
            pending.add(p.add(0, 0, 1));
            pending.add(p.add(0, 0, -1));
        }
        if (!inside || patch.isEmpty()) {
            return new TempleFloor(Map.copyOf(patch), false, Map.of(), List.of(), Set.of(), 0);
        }
        if (previous != null && previous.complete && previous.patch.equals(patch)) return previous;

        Map<String, Integer> counts = new HashMap<>();
        long other = 0;
        for (String colour : patch.values()) {
            counts.merge(colour, 1, Integer::sum);
            if (!BUTTONS.containsKey(colour)) other++;
        }
        var order = BUTTONS.keySet().stream().filter(counts::containsKey)
                .sorted(Comparator.comparingInt(counts::get)).toList();
        Set<String> ties = new HashSet<>();
        for (int i = 1; i < order.size(); i++) {
            String a = order.get(i - 1), b = order.get(i);
            if (counts.get(a).equals(counts.get(b))) {
                ties.add(a);
                ties.add(b);
            }
        }
        return new TempleFloor(Map.copyOf(patch), true, Map.copyOf(counts), order, Set.copyOf(ties), other);
    }

    String label(int index) {
        return (index + 1) + (ties.contains(order.get(index)) ? "?" : "");
    }
}
