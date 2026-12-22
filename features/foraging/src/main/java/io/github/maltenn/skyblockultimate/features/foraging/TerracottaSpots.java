package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.HashMap;
import java.util.Map;

/** Source: Skyblocker TerracottaPuzzle.java coordinates and mapping; needs live check. */
final class TerracottaSpots {
    static final String BLOCK = "minecraft:orange_glazed_terracotta";
    static final Vec3 CENTRE = new Vec3(-636.5, 62, 80);
    static final int REACH = 16, VERTICAL = 8, PAIRS = 16;
    static final Map<Vec3, Integer> SLOTS;
    private static final Vec3[] FLOOR = new Vec3[PAIRS];
    // Clockwise from north. Wall N/E/S/W requires floor W/S/E/N.
    private static final int[] TARGET = {3, 2, 1, 0};

    static {
        var slots = new HashMap<Vec3, Integer>();
        for (int i = 0; i < PAIRS; i++) {
            int x = -633 - i % 8;
            int row = i / 8;
            slots.put(new Vec3(x, 66 - row, 85), i);
            FLOOR[i] = new Vec3(x, 59, 76 - row);
            slots.put(FLOOR[i], PAIRS + i);
        }
        SLOTS = Map.copyOf(slots);
    }

    private TerracottaSpots() {}

    static Vec3 floor(int slot) { return FLOOR[slot]; }
    static int target(int wall) { return TARGET[wall]; }
}
