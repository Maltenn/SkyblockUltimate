package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.TerracottaSpots.PAIRS;

/** One snapshot, with each wall slot paired to the floor slot one half-array away. */
final class TerracottaBoard {
    private final int[] turns = new int[PAIRS];
    private int left, clicks;
    private boolean complete = true;

    TerracottaBoard(int[] facing, boolean reverse) {
        for (int i = 0; i < PAIRS; i++) {
            int wall = facing[i], floor = facing[i + PAIRS];
            if (wall < 0 || floor < 0) {
                complete = false;
                continue;
            }
            int clockwise = (TerracottaSpots.target(wall) - floor + 4) % 4;
            if (clockwise == 0) continue;
            int turn = clockwise == 3 ? -1 : clockwise;
            turns[i] = reverse && turn != 2 ? -turn : turn;
            left++;
            clicks += Math.abs(turn);
        }
    }

    int turns(int slot) { return turns[slot]; }
    int left() { return left; }
    int clicks() { return clicks; }
    boolean complete() { return complete; }
    boolean solved() { return complete && left == 0; }
}
