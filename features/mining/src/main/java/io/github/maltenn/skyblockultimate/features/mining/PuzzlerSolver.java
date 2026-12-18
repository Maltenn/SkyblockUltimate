package io.github.maltenn.skyblockultimate.features.mining;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

final class PuzzlerSolver {
    // Source: Skyblocker Puzzler.java; not yet confirmed by a recording
    static final int START_X = 181;
    static final int START_Z = 135;
    static final int FLOOR_Y = 195;

    record Step(int x, int z) {}
    record Answer(int x, int y, int z, int east, int south, List<Step> path) {}

    private PuzzlerSolver() {}

    static Optional<Answer> solve(String arrows) {
        if (arrows == null || arrows.isBlank()) return Optional.empty();
        List<Step> path = new ArrayList<>(arrows.length());
        int east = 0;
        int south = 0;
        for (char arrow : arrows.toCharArray()) {
            // The player faces south, so left is east.
            switch (arrow) {
                case '◀' -> east++;
                case '▶' -> east--;
                case '▲' -> south++;
                case '▼' -> south--;
                default -> { return Optional.empty(); }
            }
            path.add(new Step(START_X + east, START_Z + south));
        }
        Step end = path.getLast();
        return Optional.of(new Answer(end.x(), FLOOR_Y, end.z(), east, south, List.copyOf(path)));
    }

    static String offsetText(int east, int south) {
        if (east == 0 && south == 0) return "at the start";
        List<String> axes = new ArrayList<>(2);
        if (east != 0) axes.add(Math.abs(east) + (east > 0 ? " east" : " west"));
        if (south != 0) axes.add(Math.abs(south) + (south > 0 ? " south" : " north"));
        return String.join(", ", axes);
    }
}
