package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.WaterBoard.*;

import io.github.maltenn.skyblockultimate.features.dungeons.WaterPlanner.Move;
import io.github.maltenn.skyblockultimate.features.dungeons.WaterPlanner.Plan;
import java.util.*;

/** The plans players timed on the four boards the room can have. They need a dry board with three closed doors. */
final class WaterPlans {
    private static final int GOLD = 1, QUARTZ = 2, DIAMOND = 3, EMERALD = 4, TERRACOTTA = 5;
    /** Per board and switch: where one of its blocks is before any lever, as right, up and behind the entrance. */
    static final int[][][] FIRST = {
            {{0, -2, 0}, {1, -1, 0}, {1, -4, 1}, {0, -5, 1}, {-1, -10, 1}, {-1, -1, 1}},
            {{2, -1, 1}, {3, -2, 0}, {-1, 0, 0}, {-2, -1, 0}, {1, 0, 1}, {0, -3, 1}},
            {null, {-4, -1, 1}, {1, 0, 0}, {-1, 0, 1}, {-6, 0, 0}, null},
            {{5, -1, 0}, {1, 0, 0}, {-1, 0, 1}, {-3, -4, 1}, {1, -4, 0}, {-4, -5, 1}}};
    private static final Map<String, Plan> PLANS = load();

    private WaterPlans() {
    }

    private static Map<String, Plan> load() {
        var plans = new HashMap<String, Plan>();
        for (String[] row : PuzzleData.rows("water_plans")) {
            var moves = new ArrayList<Move>();
            for (int i = 4; i < row.length; i++) {
                String[] move = row[i].split("@");
                int type = 0;
                while (!WaterFrame.NAMES.get(type).equalsIgnoreCase(move[0])) type++;
                moves.add(new Move(type, ticks(move[1])));
            }
            plans.put(row[0] + row[1] + row[2], new Plan(List.copyOf(moves), row[3].isEmpty() ? -1 : ticks(row[3])));
        }
        return Map.copyOf(plans);
    }

    private static int ticks(String seconds) {
        return (int) Math.round(Double.parseDouble(seconds) * 20);
    }

    static Set<String> keys() {
        return PLANS.keySet();
    }

    /** 1 to 4, from the two switches beside the entrance, or 0. */
    static int variant(WaterBoard board) {
        int beside = 0;
        for (int i : new int[]{ENTRY - 1, ENTRY + 1, ENTRY - WIDTH - 1, ENTRY - WIDTH + 1}) {
            if (board.cells[i] >= 0) beside |= 1 << board.cells[i];
        }
        int variant = has(beside, GOLD, TERRACOTTA) ? 1 : has(beside, EMERALD, QUARTZ) ? 2
                : has(beside, QUARTZ, DIAMOND) ? 3 : has(beside, GOLD, QUARTZ) ? 4 : 0;
        return variant > 0 && pulled(board, variant) >= 0 ? variant : 0;
    }

    private static boolean has(int types, int a, int b) {
        return (types & 1 << a) != 0 && (types & 1 << b) != 0;
    }

    /** The levers that are not as the room starts, or -1 when the board is another one. */
    private static int pulled(WaterBoard board, int variant) {
        int pulled = 0;
        for (int type = 0; type < 6; type++) {
            int[] at = FIRST[variant - 1][type];
            if (at == null) continue;
            int cell = ENTRY + at[1] * WIDTH + at[0];
            if (board.cells[cell] != type) return -1;
            if (board.front(cell) != (at[2] == 0)) pulled |= 1 << type;
        }
        return pulled;
    }

    static boolean known(WaterBoard board) {
        return Integer.bitCount(board.closed) == 3 && variant(board) > 0;
    }

    /** From a dry board, whatever levers were pulled before. */
    static Optional<Plan> plan(WaterBoard board, boolean fast) {
        if (!known(board) || !board.wet.isEmpty()) return Optional.empty();
        int variant = variant(board);
        var key = new StringBuilder(fast ? "fast" : "steady").append(variant);
        for (int g = 0; g < 5; g++) if ((board.closed & 1 << g) != 0) key.append(g);
        var plan = PLANS.get(key.toString());
        if (plan == null) return Optional.empty();
        int before = pulled(board, variant);
        int water = plan.moves().indexOf(new Move(WaterFrame.SOURCE, 0));
        for (var move : plan.moves().subList(0, water)) before ^= 1 << move.type();
        // Down one side and up the other, which ends at the water.
        var moves = new ArrayList<Move>();
        for (int type = 0; type < 6; type++) if ((before & 1 << type) != 0) moves.add(new Move(type, 0));
        moves.addAll(plan.moves().subList(water, plan.moves().size()));
        return Optional.of(new Plan(List.copyOf(moves), plan.finish()));
    }
}
