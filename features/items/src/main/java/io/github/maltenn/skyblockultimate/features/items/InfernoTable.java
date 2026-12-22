package io.github.maltenn.skyblockultimate.features.items;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

final class InfernoTable {
    private static final Map<Integer, Integer> SECONDS = new HashMap<>();
    private static final Map<String, Integer> RATES = new HashMap<>();
    private static final Map<String, InfernoFuel> FUELS = new HashMap<>();

    static {
        var stream = InfernoTable.class.getResourceAsStream("/data/items/inferno_minion.tsv");
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            for (String line; (line = reader.readLine()) != null;) {
                if (line.startsWith("#") || line.isBlank()) continue;
                String[] f = line.split("\t");
                switch (f[0]) {
                    case "tier" -> SECONDS.put(Integer.valueOf(f[1]), Integer.valueOf(f[2]));
                    case "rate" -> RATES.put(f[1], Integer.valueOf(f[2]));
                    case "fuel" -> FUELS.put(f[1], new InfernoFuel(f[1], f[2], Integer.parseInt(f[3]),
                            f[4], f[5], Integer.parseInt(f[6]), Integer.parseInt(f[7])));
                    default -> throw new IllegalArgumentException(line);
                }
            }
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private InfernoTable() {}

    static int seconds(int tier) { return SECONDS.getOrDefault(tier, 0); }
    static int rate(String name) { return RATES.get(name); }
    static InfernoFuel fuel(String id) { return FUELS.get(id); }

    static InfernoFuel byLore(int speed, String name) {
        for (var fuel : FUELS.values()) {
            if (fuel.speed() == speed && fuel.name().equals(name)) return fuel;
        }
        return null;
    }
}
