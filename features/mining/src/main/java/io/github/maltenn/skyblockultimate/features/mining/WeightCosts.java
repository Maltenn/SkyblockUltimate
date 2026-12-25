package io.github.maltenn.skyblockultimate.features.mining;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

record WeightCosts(List<Row> rows) {
    record Row(String group, String id, long cost, String name) {}

    static final WeightCosts DEFAULT = load();

    private static WeightCosts load() {
        try (var stream = WeightCosts.class.getResourceAsStream("/data/mining/weight_costs.csv")) {
            return new WeightCosts(new String(stream.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .skip(2).map(line -> {
                        String[] f = line.split(",");
                        return new Row(f[0], f[1], Long.parseLong(f[2]), f[3]);
                    }).toList());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    WeightCosts override(String text) {
        if (text.isBlank()) return this;
        Map<String, Row> result = new LinkedHashMap<>();
        rows.forEach(row -> result.put(row.id, row));
        for (String line : text.split("[,;\\n]")) {
            String[] pair = line.split("=", -1);
            Row row = result.get(pair[0].strip());
            if (row == null) throw new IllegalArgumentException("No item called \"" + pair[0].strip() + "\" in the amounts for one point");
            long cost;
            try {
                cost = pair.length == 2 ? Long.parseLong(pair[1].strip()) : 0;
            } catch (NumberFormatException e) {
                cost = 0;
            }
            if (cost <= 0) throw new IllegalArgumentException("The amount for " + row.id + " must be a whole number above 0");
            result.put(row.id, new Row(row.group, row.id, cost, row.name));
        }
        return new WeightCosts(List.copyOf(result.values()));
    }
}
