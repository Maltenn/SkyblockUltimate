package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.skyblock.CollectionProgress;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Recipe requirements by output id, built by tools/recipes/build_craft_needs.py. */
@Experimental
public final class CraftUnlocks {
    /** A collection tier and its co-op threshold. */
    @Experimental
    public record Unlock(String collection, String category, int tier, long amount) {
        public String text() {
            return collection + " " + CollectionProgress.roman(tier);
        }

        /** Rounded amounts can be short of a tier already reached, and a menu tier can lag the amount. */
        public boolean met(PlayerProgress.Collection now) {
            return now.tier() >= tier || now.amount() >= amount;
        }
    }

    private static final Map<String, Unlock> COLLECTIONS = new HashMap<>();
    private static final Map<String, ItemNeed> SLAYERS = new HashMap<>();

    private CraftUnlocks() {}

    static {
        try (var in = CraftUnlocks.class.getResourceAsStream("/data/items/craft_needs.tsv");
             var reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            for (String line; (line = reader.readLine()) != null;) {
                if (line.startsWith("#") || line.isBlank()) continue;
                String[] row = line.split("\t");
                if (row[0].equals("slayer")) {
                    SLAYERS.put(row[1], new ItemNeed("SLAYER", row[2], Integer.parseInt(row[3])));
                } else {
                    COLLECTIONS.put(row[1], new Unlock(row[2], row[3], Integer.parseInt(row[4]), Long.parseLong(row[5])));
                }
            }
        } catch (IOException broken) {
            throw new IllegalStateException("craft_needs.tsv", broken);
        }
    }

    public static Optional<Unlock> collection(String output) {
        return Optional.ofNullable(COLLECTIONS.get(output));
    }

    public static Optional<ItemNeed> slayer(String output) {
        return Optional.ofNullable(SLAYERS.get(output));
    }
}
