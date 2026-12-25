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

    private record Formula(double a, double b, double c) {
        double logs(double sweep) {
            return sweep <= c ? 0 : Math.max(0, a * Math.log(sweep - c) + b);
        }

        double inverse(double logs) {
            return Math.exp((logs - b) / a) + c;
        }
    }

    private static final Map<String, Formula> FORMULAS = Map.of(
            "fig", new Formula(3.21, -1.441, 1.355),
            "mangrove", new Formula(3.32, -6.589, 40.986));
    /** Sweep needed for 1, 2, 3… logs of a Helix Tree. Source: Skyblocker SweepOverlay.java (LGPL-3.0-or-later). */
    private static final double[] HELIX = {150, 160, 170, 200, 230, 260, 320, 380, 440, 540, 640, 740, 890, 1040, 1190,
            1390, 1590, 1790, 1990, 2190};
    private static final Pattern TREE = Pattern.compile("[a-z]+(?:_[a-z]+)*");
    private final Map<String, LinkedHashMap<Double, Double>> data = new HashMap<>();
    private int revision;

    /** Grows with every change of an estimate. */
    int revision() { return revision; }

    static OptionalDouble expected(String tree, double sweep) {
        Formula formula = FORMULAS.get(tree);
        if (formula != null) return OptionalDouble.of(formula.logs(sweep));
        return switch (tree) {
            case "oak", "spruce", "birch", "acacia", "jungle", "dark_oak" ->
                    OptionalDouble.of(Math.clamp(sweep, 0, 35));
            case "helix" -> OptionalDouble.of(helix(sweep));
            default -> OptionalDouble.empty();
        };
    }

    private static double helix(double sweep) {
        int logs = 0;
        while (logs < HELIX.length && sweep >= HELIX[logs]) logs++;
        if (logs == 0 || logs == HELIX.length) return logs;
        return logs + (sweep - HELIX[logs - 1]) / (HELIX[logs] - HELIX[logs - 1]);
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
        Formula formula = FORMULAS.get(tree);
        if (formula != null) return OptionalDouble.of(formula.inverse(logs));
        if (tree.equals("helix")) return logs <= HELIX.length
                ? OptionalDouble.of(HELIX[(int) Math.ceil(logs) - 1]) : OptionalDouble.empty();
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
