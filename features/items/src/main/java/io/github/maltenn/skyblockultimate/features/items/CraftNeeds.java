package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.ItemNeed;
import io.github.maltenn.skyblockultimate.api.item.Recipe;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;

/**
 * What opens a recipe: a collection tier or a Slayer level from {@code data/items/craft_needs.tsv}
 * ({@code tools/recipes/build_craft_needs.py}), and the Heart of the Mountain tier the recipe itself names.
 */
final class CraftNeeds {
    private static final String HOTM = "Needs HotM ";
    private static final Map<String, List<String[]>> ROWS = load();

    private CraftNeeds() {}

    private static Map<String, List<String[]>> load() {
        var rows = new HashMap<String, List<String[]>>();
        try (var in = CraftNeeds.class.getResourceAsStream("/data/items/craft_needs.tsv");
             var reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            for (String line; (line = reader.readLine()) != null;) {
                if (line.startsWith("#") || line.isBlank()) continue;
                String[] row = line.split("\t");
                rows.computeIfAbsent(row[1], key -> new ArrayList<>(1)).add(row);
            }
        } catch (IOException broken) {
            throw new IllegalStateException("craft_needs.tsv", broken);
        }
        return rows;
    }

    /** @param mountain the player's Heart of the Mountain tier, empty while nobody has seen it */
    static List<AccessoryNeed> of(Recipe recipe, PlayerProgress progress, OptionalLong mountain) {
        var needs = new ArrayList<AccessoryNeed>();
        for (String[] row : ROWS.getOrDefault(recipe.outputs().getFirst().key(), List.of())) {
            needs.add(row[0].equals("slayer")
                    ? AccessoryNeed.use(new ItemNeed("SLAYER", row[2], Integer.parseInt(row[3])), progress, mountain)
                    : AccessoryNeed.collection(new AccessoryChains.Unlock(row[2], row[3], Integer.parseInt(row[4]),
                            Long.parseLong(row[5])), progress));
        }
        recipe.requirement().filter(text -> text.startsWith(HOTM)).ifPresent(text -> needs.add(AccessoryNeed.mountain(
                Integer.parseInt(text.substring(HOTM.length()).replaceFirst("\\D.*", "")), mountain)));
        return needs;
    }
}
