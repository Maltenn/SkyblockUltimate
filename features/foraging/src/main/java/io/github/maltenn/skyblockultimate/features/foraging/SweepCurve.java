package io.github.maltenn.skyblockultimate.features.foraging;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.StringJoiner;
import java.util.TreeMap;
import java.util.regex.Pattern;

final class SweepCurve {
    record Estimate(OptionalDouble logs, String confidence, double mismatch) {}

    /**
     * The Sweep each whole log needs, first log first, on a trunk. Since 2026-08-24, from Skyblocker's
     * SweepOverlay.java (LGPL-3.0-or-later); docs/game/guides/foraging.md has the same steps.
     */
    private static final Map<String, int[]> STEPS = Map.of(
            "fig", new int[]{7, 9, 11, 16, 21, 26, 34, 42, 50, 62, 74, 86, 102, 118, 134, 154, 174, 194, 214, 234},
            "mangrove", new int[]{50, 55, 60, 75, 90, 105, 130, 155, 180, 230, 280, 330, 405, 480, 555, 655, 755, 855,
                    955, 1055},
            "helix", new int[]{150, 160, 170, 200, 230, 260, 320, 380, 440, 540, 640, 740, 890, 1040, 1190, 1390, 1590,
                    1790, 1990, 2190});
    private static final Map<String, Double> TOUGHNESS = Map.of("fig", 10.0, "mangrove", 50.0, "helix", 150.0);
    private static final Pattern TREE = Pattern.compile("[a-z]+(?:_[a-z]+)*");
    private final Map<String, LinkedHashMap<Double, Double>> data = new HashMap<>();
    private int revision;

    /** Grows with every change of an estimate. */
    int revision() { return revision; }

    static OptionalDouble expected(String tree, double sweep) {
        int[] steps = STEPS.get(tree);
        if (steps != null) {
            int logs = 0;
            while (logs < steps.length && sweep >= steps[logs]) logs++;
            return OptionalDouble.of(logs);
        }
        return switch (tree) {
            case "oak", "spruce", "birch", "acacia", "jungle", "dark_oak" ->
                    OptionalDouble.of(Math.clamp(sweep, 0, 35));
            default -> OptionalDouble.empty();
        };
    }

    /** Branches are half as tough and follow steps we do not know. */
    static boolean branch(String tree, Double toughness) {
        Double trunk = TOUGHNESS.get(tree);
        return trunk != null && toughness != null && toughness * 2 == trunk;
    }

    // Missile and Precursor Drone soften throws. Reported results always take priority.
    static double withPenalties(double base, boolean thrown, boolean wrongStyle) {
        return base * (thrown ? .5 : 1) * (wrongStyle ? .5 : 1);
    }

    static OptionalDouble nextLog(String tree, double sweep) {
        var logs = expected(tree, sweep);
        if (logs.isEmpty()) return OptionalDouble.empty();
        return threshold(tree, Math.floor(logs.getAsDouble()) + 1);
    }

    static OptionalDouble threshold(String tree, double logs) {
        if (logs <= 0) return OptionalDouble.of(0);
        int[] steps = STEPS.get(tree);
        if (steps != null) return logs <= steps.length ? OptionalDouble.of(steps[(int) Math.ceil(logs) - 1])
                : OptionalDouble.empty();
        return logs <= 35 && expected(tree, logs).isPresent() ? OptionalDouble.of(logs) : OptionalDouble.empty();
    }

    private static double key(double sweep) {
        return Math.round(sweep * 10) / 10.0;
    }

    /** Whether anything changed: the same swing again does not. */
    boolean observe(String tree, double sweep, double logs) {
        if (!Double.isFinite(sweep) || !Double.isFinite(logs) || sweep < 0 || logs < 0
                || tree.equals("unknown") || !TREE.matcher(tree).matches()) return false;
        var points = data.computeIfAbsent(tree, ignored -> new LinkedHashMap<>());
        double at = key(sweep);
        var newest = points.lastEntry();
        if (newest != null && newest.getKey() == at && newest.getValue() == logs) return false;
        points.putLast(at, logs);
        if (points.size() > 40) points.pollFirstEntry();
        revision++;
        return true;
    }

    Estimate estimate(String tree, double sweep) {
        var baseline = expected(tree, sweep);
        var points = data.get(tree);
        if (points == null) return new Estimate(baseline, baseline.isEmpty() ? "unknown" : "documented", 0);
        double sum = 0;
        double largest = 0;
        boolean agrees = baseline.isPresent();
        if (baseline.isPresent()) {
            for (var point : points.entrySet()) {
                double actual = point.getValue();
                double delta = actual - expected(tree, point.getKey()).orElseThrow();
                sum += delta;
                largest = Math.max(largest, Math.abs(delta));
                if (Math.abs(delta) > (actual > 12 ? .02 * actual : .25)) agrees = false;
            }
            if (agrees) return new Estimate(baseline, points.size() >= 2 ? "confirmed" : "documented", 0);
        }
        double x = key(sweep);
        var sorted = new TreeMap<>(points);
        var left = sorted.floorEntry(x);
        var right = sorted.ceilingEntry(x);
        OptionalDouble result = OptionalDouble.empty();
        if (points.containsKey(x)) result = OptionalDouble.of(points.get(x));
        else if (left != null && right != null) {
            double fraction = (x - left.getKey()) / (right.getKey() - left.getKey());
            result = OptionalDouble.of(left.getValue() + fraction * (right.getValue() - left.getValue()));
        } else if (baseline.isPresent()) {
            result = OptionalDouble.of(Math.max(0, baseline.getAsDouble() + sum / points.size()));
        }
        return new Estimate(result, result.isPresent() ? "observed" : "unknown", largest);
    }

    String saved() {
        var out = new StringJoiner(";");
        data.forEach((tree, points) -> points.forEach((x, y) -> out.add(tree + "," + x + "," + y)));
        return out.toString();
    }

    // Merge so readings before profile identification can supersede saved points.
    void restore(String saved) {
        for (String point : saved.split(";")) {
            String[] fields = point.split(",");
            if (fields.length != 3) continue;
            try {
                observe(fields[0], Double.parseDouble(fields[1]), Double.parseDouble(fields[2]));
            } catch (NumberFormatException ignored) {
                // Keep the other samples.
            }
        }
    }
}
