package io.github.maltenn.skyblockultimate.features.items;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.OptionalLong;

final class GeorgeTable {
    static final GeorgeTable BUNDLED = new GeorgeTable("/skyblockultimate/george-prices.csv");
    private final Map<String, Long> prices = new HashMap<>();

    GeorgeTable(String resource) {
        var stream = GeorgeTable.class.getResourceAsStream(resource);
        if (stream == null) return;
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] row = line.strip().split(",", -1);
                if (row.length != 3 || !row[0].matches("[A-Z0-9_]+;[0-5]") || row[2].isBlank()) continue;
                try {
                    long amount = Long.parseLong(row[1].strip());
                    if (GeorgeBook.valid(amount)) prices.put(row[0], amount);
                } catch (NumberFormatException ignored) {
                    // Skip malformed rows independently.
                }
            }
        } catch (IOException ignored) {
            prices.clear();
        }
    }

    OptionalLong coins(String petKey) {
        Long amount = prices.get(petKey);
        return amount == null ? OptionalLong.empty() : OptionalLong.of(amount);
    }
}
