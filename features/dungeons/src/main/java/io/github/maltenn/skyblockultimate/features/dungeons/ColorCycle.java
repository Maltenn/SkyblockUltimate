package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

final class ColorCycle {
    // An F7/M7 recording decides the pane ids, forward order and whether right clicks go back.
    private static final List<String> CYCLE = List.of("minecraft:red_stained_glass_pane",
            "minecraft:orange_stained_glass_pane", "minecraft:yellow_stained_glass_pane",
            "minecraft:green_stained_glass_pane", "minecraft:blue_stained_glass_pane");

    /** What one wrong click can cost: a step away from ours and a step towards another. */
    private static final int HOLD = 2;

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

    static Optional<String> turn(String id, int direction) {
        var step = step(id);
        return step.isEmpty() ? Optional.empty()
                : Optional.of(CYCLE.get(Math.floorMod(step.getAsInt() + direction, CYCLE.size())));
    }

    static int cost(Map<Integer, Integer> steps, int target, boolean bothWays) {
        return steps.values().stream().mapToInt(step -> Math.abs(clicks(step, target, bothWays))).sum();
    }

    /** One step nearer to a colour that takes the fewest clicks. Several can. */
    static boolean closer(Map<Integer, Integer> before, Map<Integer, Integer> after) {
        int best = plan(before, true).total();
        for (int target = 0; target < CYCLE.size(); target++) {
            int cost = cost(before, target, true);
            if (cost == best && cost(after, target, true) == cost - 1) return true;
        }
        return false;
    }

    static Plan plan(Map<Integer, Integer> steps, boolean bothWays) {
        return plan(steps, bothWays, -1);
    }

    /**
     * @param held the colour of the plan the player is working through, or -1. It stays until another colour saves more
     *             than one wrong click can cost, so numbers never jump to another of two equal answers halfway.
     */
    static Plan plan(Map<Integer, Integer> steps, boolean bothWays, int held) {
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
        if (held >= 0) {
            int cost = cost(steps, held, bothWays);
            if (cost - total <= HOLD) {
                best = held;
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
