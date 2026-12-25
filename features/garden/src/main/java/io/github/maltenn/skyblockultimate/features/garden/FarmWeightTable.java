package io.github.maltenn.skyblockultimate.features.garden;

import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.*;

record FarmWeightTable(Map<String, String> crops, Map<String, String> pests, Map<String, BigDecimal> costs) {
    static final FarmWeightTable DEFAULT = load();
    static final List<String> MINIONS = List.of("Wheat", "Carrot", "Potato", "Pumpkin", "Melon", "Mushroom",
            "Cocoa Beans", "Cactus", "Sugar Cane", "Nether Wart", "Flower", "Sunflower");
    static final List<String> MEDALS = List.of("diamond", "platinum", "gold");

    private static FarmWeightTable load() {
        var crops = new LinkedHashMap<String, String>();
        var pests = new LinkedHashMap<String, String>();
        var costs = new HashMap<String, BigDecimal>();
        try (var in = FarmWeightTable.class.getResourceAsStream("/data/garden/farming_weight.csv")) {
            for (String row : new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList()) {
                if (row.startsWith("#") || row.startsWith("kind,")) continue;
                var parts = row.split(",");
                costs.put(parts[1], new BigDecimal(parts[2]));
                switch (parts[0]) {
                    case "crop" -> crops.put(parts[1], parts[3]);
                    case "pest" -> pests.put(parts[3], parts[1].split("@")[0]);
                    case "bonus" -> { }
                    default -> throw new IllegalStateException(row);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return new FarmWeightTable(Collections.unmodifiableMap(crops), Collections.unmodifiableMap(pests), Map.copyOf(costs));
    }

    FarmWeightTable override(String text) {
        if (text.isBlank()) return this;
        var next = new HashMap<>(costs);
        int line = 0;
        for (String row : text.lines().toList()) {
            line++;
            if (row.isBlank()) continue;
            int equals = row.indexOf('=');
            if (equals > 0) {
                String id = row.substring(0, equals).strip();
                try {
                    var value = new BigDecimal(row.substring(equals + 1).strip());
                    if (next.containsKey(id) && value.signum() >= (crops.containsKey(id) ? 1 : 0)
                            && value.scale() >= 0 && value.scale() <= 16 && value.precision() <= 20) {
                        next.put(id, value);
                        continue;
                    }
                } catch (NumberFormatException ignored) {
                    // Report the source line for both unknown ids and invalid numbers.
                }
            }
            throw new IllegalArgumentException("Own crops per weight, line " + line + ": write it like WHEAT=100000");
        }
        return new FarmWeightTable(crops, pests, Map.copyOf(next));
    }
}
