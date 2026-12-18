package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.skyblock.DancePatterns;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** One pipe-separated sequence per profile. A bare sequence belongs to the unnamed profile. */
final class DanceMemory {
    static final int LIMIT = 200;

    private DanceMemory() {}

    static List<DanceStep> parse(String text) {
        var steps = new ArrayList<DanceStep>();
        for (String label : text.split("\\|", LIMIT + 1)) {
            if (steps.size() == LIMIT) return List.of();
            var step = DanceStep.parse(label, DancePatterns.STEP.compiled());
            if (step.isEmpty()) return List.of();
            steps.add(step.get());
        }
        return List.copyOf(steps);
    }

    static String encode(List<DanceStep> steps) {
        return steps.stream().limit(LIMIT).map(DanceStep::label).collect(Collectors.joining("|"));
    }

    static String read(String text, String profile) {
        return text.lines().filter(line -> owner(line).equals(profile))
                .map(line -> line.substring(line.indexOf('=') + 1)).findFirst().orElse("");
    }

    static String update(String text, String profile, List<DanceStep> steps) {
        var rows = new ArrayList<String>();
        text.lines().filter(line -> !owner(line).equals(profile)).forEach(rows::add);
        if (!steps.isEmpty()) rows.add((profile.isEmpty() ? "" : profile + "=") + encode(steps));
        return String.join("\n", rows);
    }

    private static String owner(String row) {
        int end = row.indexOf('=');
        return end < 0 ? "" : row.substring(0, end);
    }
}
