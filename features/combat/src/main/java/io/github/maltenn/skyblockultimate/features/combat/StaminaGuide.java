package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

final class StaminaGuide {
    /** Skyblocker StaminaTestHelper, UNVERIFIED. Only the two walkable layers of a five-high wall. */
    static final int WIDTH = 30, MIN_WALL = 13;
    private record Gap(Box box, double wallDistance, double distance) {}

    List<Shape> shapes(BlockArea low, BlockArea high, Vec3 feet) {
        var gaps = new ArrayList<Gap>();
        for (int axis = 0; axis < 2; axis++) {
            int stride = axis == 0 ? 1 : WIDTH;
            for (int row = 0; row < WIDTH; row++) {
                int base = row * (axis == 0 ? WIDTH : 1);
                int count = 0, first = WIDTH, last = -1;
                for (int i = 0; i < WIDTH; i++) {
                    int index = base + stride * i;
                    if (!air(low, index) || !air(high, index)) {
                        first = Math.min(first, i);
                        last = i;
                        count++;
                    }
                }
                if (count < MIN_WALL) continue;
                for (int i = first + 1; i < last; i++) {
                    int index = base + stride * i;
                    if (!air(low, index) || !air(high, index)) continue;
                    var p = low.min().add(index % WIDTH, 0, index / WIDTH);
                    Box box = new Box(p, p.add(1, 2, 1));
                    double dist = axis == 0 ? p.z() + .5 - feet.z() : p.x() + .5 - feet.x();
                    if (Math.abs(dist) <= 15) gaps.add(new Gap(box, Math.abs(dist), box.center().distanceTo(feet)));
                }
            }
        }
        gaps.sort(Comparator.comparingDouble(Gap::wallDistance).thenComparingDouble(Gap::distance));
        var out = new ArrayList<Shape>();
        for (var gap : gaps) {
            out.add(new Shape.Outline(gap.box, out.isEmpty() ? 0xb347ff84 : 0x6547ff84, true, false));
            if (out.size() == 24) break;
        }
        return out;
    }

    private boolean air(BlockArea area, int index) {
        return area.ids().get(index).equals("minecraft:air");
    }
}
