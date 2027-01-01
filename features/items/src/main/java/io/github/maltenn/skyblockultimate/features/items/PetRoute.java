package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.Part;
import io.github.maltenn.skyblockultimate.api.item.PetLeveling;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.Recipe;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.RecipeStack;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import java.util.Set;

/** One starting copy and any subsequent steps at Kat. */
record PetRoute(OptionalDouble coins, int kat, Source source, Rarity start, Duration time) {
    enum Source { OWN, BUY, NPC, CRAFT }
    private static final PetRoute UNKNOWN = new PetRoute(OptionalDouble.empty(), 0, Source.BUY, null, Duration.ZERO);

    boolean owned() { return source == Source.OWN; }
    boolean ready() { return owned() && kat == 0; }

    private static PetRoute start(double price, Source source, Rarity tier) {
        return new PetRoute(OptionalDouble.of(price), 0, source, tier, Duration.ZERO);
    }

    private PetRoute cheaper(PetRoute other) {
        return other.coins.orElse(Double.POSITIVE_INFINITY) < coins.orElse(Double.POSITIVE_INFINITY) ? other : this;
    }

    /** George still prices a spare or a purchase at the catalogue's full Kat cost. */
    static PetRoute find(String type, Rarity tier, Set<String> spare, Prices prices, Recipes recipes) {
        var steps = new ArrayList<Recipe>();
        for (int i = 1; i <= tier.ordinal(); i++) {
            for (var recipe : recipes.producing(type + ";" + i)) {
                if (recipe.kind() == RecipeKind.KAT_UPGRADE) steps.add(recipe);
            }
        }
        var search = new Search(prices, recipes, KatTable.of(steps), null, Long.MAX_VALUE, Long.MAX_VALUE);
        return search.routes(type, tier, spare, null).getLast();
    }

    /** A null book selects George's buy/spare policy. Score searches keep trained and fresh routes
     * separate: a trained copy can win a later step through its level discount. */
    record Search(Prices prices, Recipes recipes, KatTable table, CraftPlanBook book, long taming, long seconds) {
        List<PetRoute> routes(String type, Rarity goal, Set<String> spare, PetScore.Copy copy) {
            var result = new ArrayList<PetRoute>();
            var path = UNKNOWN;
            Rarity previous = null;
            for (Rarity tier : Rarity.values()) {
                String key = type + ";" + tier.ordinal();
                var direct = copy != null
                        ? (tier == copy.tier() && copy.eligible() ? start(0, Source.OWN, tier) : UNKNOWN)
                        : spare.contains(key) ? start(0, Source.OWN, tier) : acquire(key, type, tier);
                if (previous != null && path != UNKNOWN) {
                    var step = table.steps().get(type + ";" + previous.ordinal());
                    if (step != null && step.time().toSeconds() <= seconds && taming >= KatPlan.taming(tier)) {
                        int level = copy == null ? 1 : previous == copy.tier() ? copy.level()
                                : new PetLeveling(type, previous).levelAt(copy.xp()).level();
                        long fee = book == null ? step.coins() : step.discounted(level);
                        double total = path.coins.orElseThrow() + fee + materials(step.materials());
                        if (Double.isFinite(total)) direct = direct.cheaper(new PetRoute(OptionalDouble.of(total),
                                path.kat + 1, path.source, path.start, path.time.plus(step.time())));
                    }
                }
                result.add(direct);
                if (tier == goal) break;
                previous = tier;
                path = direct;
            }
            return result;
        }

        private PetRoute acquire(String key, String type, Rarity tier) {
            boolean market = prices.valuation() != Valuation.NPC;
            double bin = market ? KatPlan.valid(prices.lowestBin(key)).orElse(0) : 0;
            var buy = bin > 0 ? start(bin, Source.BUY, tier) : UNKNOWN;
            if (book == null) return buy;
            var craft = UNKNOWN;
            for (var recipe : recipes.producing(key)) {
                if (recipe.kind() == RecipeKind.NPC_SHOP && market && recipe.requirement().isEmpty()
                        && recipe.inputs().isEmpty() && recipe.coins() > 0 && !key.equals("DOLPHIN;0")) {
                    // Angler Marvin needs a chapter even where the catalogue omits that requirement.
                    buy = buy.cheaper(start(recipe.coins(), Source.NPC, tier));
                } else if (recipe.kind() == RecipeKind.CRAFTING && !recipe.inputs().isEmpty()) {
                    String name = Part.name(type);
                    if (book.lock(name + " Pet").isPresent() || book.lock(name).isPresent()
                            || book.lockedId(key)) continue;
                    double price = recipe.coins() + materials(recipe.inputs());
                    if (price > 0 && Double.isFinite(price)) craft = craft.cheaper(start(price, Source.CRAFT, tier));
                }
            }
            if (tier == Rarity.COMMON && buy.coins.isPresent()
                    && buy.coins.getAsDouble() <= craft.coins.orElse(0) * 1.05) return buy;
            return buy.cheaper(craft);
        }

        private double materials(List<RecipeStack> parts) {
            if (book == null && !parts.isEmpty() && prices.valuation() == Valuation.NPC) return Double.NaN;
            double total = 0;
            for (var part : parts) {
                var price = KatPlan.material(prices, part.key());
                if (price.isEmpty()) return Double.NaN;
                total += price.getAsDouble() * part.count();
            }
            return total;
        }
    }
}
