package io.github.maltenn.skyblockultimate.features.mining;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

record WeightMath(long total, Map<String, Long> groups, boolean complete, List<String> missing) {
    static long part(long amount, long cost) {
        return Math.ceilDiv(amount * 100, cost);
    }

    boolean ready() {
        return groups.containsKey("experience") && groups.size() > 1;
    }

    static String key(WeightCosts.Row row, boolean profile) {
        return profile && row.group().equals("collection") ? "profile_" + row.id() : row.id();
    }

    static WeightMath score(WeightInputs inputs, WeightCosts costs, boolean misc, boolean profile) {
        Map<String, Long> groups = new LinkedHashMap<>();
        List<String> missing = new ArrayList<>();
        long total = 0;
        boolean complete = true;
        for (var row : costs.rows()) {
            if (!misc && row.group().equals("misc")) continue;
            var reading = inputs.get(key(row, profile));
            if (reading.state() != WeightInputs.State.KNOWN) complete = false;
            if (!reading.present()) {
                missing.add(row.name());
                continue;
            }
            long part = part(reading.amount(), row.cost());
            groups.merge(row.group(), part, Long::sum);
            total += part;
        }
        return new WeightMath(total, Map.copyOf(groups), complete, List.copyOf(missing));
    }
}
