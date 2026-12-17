package io.github.maltenn.skyblockultimate.features.combat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class LaserThresholds {
    static final String DEFAULT = "5/6,3/6,1/6";
    private static final List<Double> FALLBACK = List.of(5.0 / 6, .5, 1.0 / 6);

    private LaserThresholds() {}

    static List<Double> parse(String text) {
        var points = new ArrayList<Double>();
        try {
            for (String token : text.split(",", -1)) {
                String[] parts = token.split("/", -1);
                if (parts.length > 2) return FALLBACK;
                double value = Double.parseDouble(parts[0]);
                if (parts.length == 2) value /= Double.parseDouble(parts[1]);
                if (!(value > 0 && value < 1)) return FALLBACK;
                points.add(value);
            }
        } catch (NumberFormatException invalid) {
            return FALLBACK;
        }
        points.sort(Comparator.reverseOrder());
        return List.copyOf(points);
    }
}
