package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class PlotGrid {
    // North to south. World coordinates unverified until a recording with positions.
    private static final String[][] TABLE = {
        {"21", "13", "9", "14", "22"},
        {"15", "5", "1", "6", "16"},
        {"10", "2", null, "3", "11"},
        {"17", "7", "4", "8", "18"},
        {"23", "19", "12", "20", "24"}
    };
    static final int SIZE = 96;
    private final Map<String, Cell> learned = new HashMap<>();
    private String layout = "table";

    record Cell(int col, int row) {
        private double x() { return (col - 2) * SIZE; }
        private double z() { return (row - 2) * SIZE; }

        double distance(Vec3 p) {
            return Math.hypot(Math.max(0, Math.abs(p.x() - x()) - SIZE / 2),
                    Math.max(0, Math.abs(p.z() - z()) - SIZE / 2));
        }

        boolean covered(Vec3 p, double radius) {
            return Math.hypot(Math.abs(p.x() - x()) + SIZE / 2, Math.abs(p.z() - z()) + SIZE / 2) <= radius;
        }
    }

    String layout() { return layout; }

    static Optional<String> number(Cell c) {
        if (c.row < 0 || c.row >= TABLE.length || c.col < 0 || c.col >= TABLE[c.row].length) {
            return Optional.empty();
        }
        return Optional.ofNullable(TABLE[c.row][c.col]);
    }

    static Box bounds(Cell c, double floorY, double height) {
        return Box.around(new Vec3(c.x(), floorY, c.z()), SIZE, height);
    }

    static List<Cell> cells() {
        List<Cell> plots = new ArrayList<>();
        for (int row = 0; row < TABLE.length; row++) {
            for (int col = 0; col < TABLE[row].length; col++) {
                if (TABLE[row][col] != null) plots.add(new Cell(col, row));
            }
        }
        return List.copyOf(plots);
    }

    static Optional<Cell> locate(double x, double z) {
        if (!(x >= -240 && x < 240 && z >= -240 && z < 240)) return Optional.empty();
        int col = (int) (Math.floor(x) + 240) / SIZE;
        int row = (int) (Math.floor(z) + 240) / SIZE;
        return TABLE[row][col] == null ? Optional.empty() : Optional.of(new Cell(col, row));
    }

    /** The middle, with the barn: no plot. */
    static boolean middle(double x, double z) {
        return x >= -SIZE / 2 && x < SIZE / 2 && z >= -SIZE / 2 && z < SIZE / 2;
    }

    Optional<String> plotAt(double x, double z) {
        return locate(x, z).flatMap(this::plotAt);
    }

    Optional<String> plotAt(Cell c) {
        for (var entry : learned.entrySet()) {
            if (c.equals(entry.getValue())) return Optional.of(entry.getKey());
        }
        String number = TABLE[c.row][c.col];
        return learned.containsKey(number) ? Optional.empty() : Optional.of(number);
    }

    Optional<Cell> cell(String plot) {
        if (learned.containsKey(plot)) return Optional.of(learned.get(plot));
        for (int row = 0; row < 5; row++) {
            for (int col = 0; col < 5; col++) {
                if (plot.equals(TABLE[row][col])) return Optional.of(new Cell(col, row));
            }
        }
        return Optional.empty();
    }

    Vec3 centre(String plot, double y) {
        Cell c = cell(plot).orElseThrow();
        return new Vec3(c.x(), y, c.z());
    }

    Box box(String plot, double floorY, double height) {
        return Box.around(centre(plot, floorY), SIZE, height);
    }

    void learn(String plot, double x, double z) {
        locate(x, z).filter(c -> Math.abs(x - c.x()) <= SIZE / 2 - 3 && Math.abs(z - c.z()) <= SIZE / 2 - 3)
                .ifPresent(c -> learn(plot, c));
    }

    void learn(String plot, Cell c) {
        if (c.col < 0 || c.col >= 5 || c.row < 0 || c.row >= 5 || plot.isBlank()) return;
        String number = TABLE[c.row][c.col];
        if (number == null || c.equals(learned.get(plot))) return;
        learned.values().remove(c);
        learned.put(plot, c);
        if (!number.equals(plot)) layout = "corrected";
        else if (layout.equals("table")) layout = "confirmed";
    }
}
