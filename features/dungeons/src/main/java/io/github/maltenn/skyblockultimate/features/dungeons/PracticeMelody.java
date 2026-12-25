package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.random.RandomGenerator;

// Three rows between two marker rows, as in Odin (MelodyHandler.kt takes clicks on slots 16, 25 and 34 only).
// The default ten-tick beat still needs live timing.
final class PracticeMelody {
    static final int ROWS = 3;
    private final RandomGenerator random;
    private final int speed;
    private int ticks;
    private int direction = 1;
    private int column = 1;
    private int row = 1;
    private int target;

    PracticeMelody(RandomGenerator random, int speed) {
        this.random = random;
        this.speed = speed;
        target = random.nextInt(1, 6);
    }

    int column() { return column; }
    int target() { return target; }
    int row() { return row; }
    int button() { return row * 9 + 7; }
    boolean solved() { return row > ROWS; }

    boolean tick() {
        if (solved() || ++ticks < speed) return false;
        ticks = 0;
        if (column == 5) direction = -1;
        if (column == 1) direction = 1;
        column += direction;
        return true;
    }

    boolean click(int slot) {
        if (solved() || slot != button() || column != target) return false;
        row++;
        if (!solved()) target = random.nextInt(1, 6);
        return true;
    }
}
