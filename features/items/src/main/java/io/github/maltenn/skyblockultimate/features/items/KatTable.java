package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.PetInfo;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.Recipe;
import io.github.maltenn.skyblockultimate.api.item.RecipeStack;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Kat's rarity steps by the pet handed over, from the recipe catalogue. */
record KatTable(Map<String, Step> steps) {
    /** Patch 0.28 replaced the Rock's coin prices with Andesite Chunks. The catalogue still has the coins. */
    private static final Set<String> OUTDATED = Set.of("ROCK");

    /**
     * @param coins the price before the discount for the pet's level
     * @param materials without the pet itself
     */
    record Step(String to, Rarity tier, long coins, Duration time, List<RecipeStack> materials) {
        // Skysoft RecipePetLevelKey.kt: 0.3% per level applies only to Kat's coins.
        long discounted(int level) {
            return coins * (1000 - 3L * Math.min(100, level)) / 1000;
        }
    }

    static KatTable of(List<Recipe> recipes) {
        var steps = new HashMap<String, Step>();
        for (Recipe recipe : recipes) {
            String to = recipe.outputs().getFirst().key();
            int split = to.lastIndexOf(';');
            if (split < 1 || recipe.time().isEmpty() || OUTDATED.contains(to.substring(0, split))) continue;
            int tier;
            try {
                tier = Integer.parseInt(to.substring(split + 1));
            } catch (NumberFormatException notAPet) {
                continue;
            }
            if (tier < 1 || tier >= Rarity.values().length) continue;
            String from = to.substring(0, split) + ";" + (tier - 1);
            if (recipe.inputs().stream().noneMatch(part -> part.key().equals(from))) continue;
            steps.put(from, new Step(to, Rarity.values()[tier], recipe.coins(), recipe.time().get(),
                    recipe.inputs().stream().filter(part -> !part.key().equals(from)).toList()));
        }
        return new KatTable(Map.copyOf(steps));
    }

    Optional<Step> from(PetInfo pet) {
        return Optional.ofNullable(steps.get(pet.type() + ";" + pet.tier().ordinal()));
    }
}
