package io.github.maltenn.skyblockultimate.api.estimate;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Experimental
public final class ReforgeStones {
    private static final Map<String, String> STONES = load();

    private ReforgeStones() {}

    private static Map<String, String> load() {
        Map<String, String> stones = new HashMap<>();
        for (String line : UpgradeTable.resource("reforge_stones.tsv")) {
            String[] pair = line.split("\t", -1);
            if (pair.length != 2 || pair[1].isBlank()) continue;
            for (String key : pair[0].split("\\|")) {
                if (!key.isBlank()) stones.put(key, pair[1]);
            }
        }
        return Map.copyOf(stones);
    }

    public static Optional<String> stone(String modifier) {
        return Optional.ofNullable(STONES.get(modifier.toLowerCase(Locale.ROOT)));
    }

    public static Optional<String> stoneId(String modifier, Prices prices) {
        return stone(modifier).flatMap(prices::idForName);
    }
}
