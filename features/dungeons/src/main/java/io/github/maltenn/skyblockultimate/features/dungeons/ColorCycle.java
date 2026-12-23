package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

final class ColorCycle {
    // An F7/M7 recording decides the pane ids, forward order and whether right clicks go back.
    private static final List<String> CYCLE = List.of("minecraft:red_stained_glass_pane",
            "minecraft:orange_stained_glass_pane", "minecraft:yellow_stained_glass_pane",
            "minecraft:green_stained_glass_pane", "minecraft:blue_stained_glass_pane");

    record Plan(int target, Map<Integer, Integer> clicks, int total) {
        String colour() {
            return DyeColours.ofItem(CYCLE.get(target)).orElseThrow();
        }
    }

    private ColorCycle() {}

    static OptionalInt step(String itemId) {
        int index = itemId == null ? -1 : CYCLE.indexOf(itemId);
        return index < 0 ? OptionalInt.empty() : OptionalInt.of(index);
    }

    static boolean adjacent(int from, int direction, String id) {
        return CYCLE.get(Math.floorMod(from + direction, CYCLE.size())).equals(id);
    }

    static Plan plan(Map<Integer, Integer> steps, boolean bothWays) {
        int[] counts = new int[CYCLE.size()];
        for (int step : steps.values()) counts[step]++;
        int best = 0;
        int total = Integer.MAX_VALUE;
        for (int target = 0; target < counts.length; target++) {
            int cost = 0;
            for (int from = 0; from < counts.length; from++) {
                cost += counts[from] * Math.abs(clicks(from, target, bothWays));
            }
            // In cycle order, keeping the incumbent breaks the final tie by lower index.
            if (cost < total || (cost == total && counts[target] > counts[best])) {
                best = target;
                total = cost;
            }
        }
        var moves = new HashMap<Integer, Integer>();
        for (var pane : steps.entrySet()) moves.put(pane.getKey(), clicks(pane.getValue(), best, bothWays));
        return new Plan(best, Map.copyOf(moves), total);
    }

    private static int clicks(int from, int target, boolean bothWays) {
        int forward = Math.floorMod(target - from, CYCLE.size());
        return bothWays && forward > CYCLE.size() / 2 ? forward - CYCLE.size() : forward;
    }
}
