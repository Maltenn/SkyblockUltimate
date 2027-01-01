package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.Part;
import io.github.maltenn.skyblockultimate.api.item.PetLeveling;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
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

    /** Score keeps trained and fresh paths separate. George uses full fees and can take any
     * tier up to Mythic above the requested minimum. */
    record Search(Prices prices, Recipes recipes, KatTable table, CraftAccess access, long taming, long seconds) {
        private record Policy(boolean george, String zooPet) {
            static final Policy SCORE = new Policy(false, "");
        }

        String missing(String type, Rarity minimum) {
            // A lower locked starting copy matters only if Kat can take it all the way.
            for (int i = Rarity.MYTHIC.ordinal(); i >= 0; i--) {
                String key = type + ";" + i;
                if (i < minimum.ordinal() && !table.steps().containsKey(key)) break;
                if (access.locked(key) && recipes.producing(key).stream().anyMatch(r -> r.kind() == RecipeKind.CRAFTING)) {
                    String need = access.missing(key);
                    if (!need.isEmpty()) return need;
                }
            }
            return "";
        }

        PetRoute forGeorge(String type, Rarity minimum, Set<String> spare, String zooPet) {
            var policy = new Policy(true, zooPet);
            var best = routes(type, minimum, spare, null, policy).getLast();
            // Upgrading beyond the minimum can only add cost. Compare direct copies above it.
            for (int i = minimum.ordinal() + 1; i <= Rarity.MYTHIC.ordinal() && !best.ready(); i++) {
                String key = type + ";" + i;
                Rarity tier = Rarity.values()[i];
                if (spare.contains(key)) return start(0, Source.OWN, tier);
                best = best.cheaper(acquire(key, type, tier, policy));
            }
            return best;
        }

        List<PetRoute> routes(String type, Rarity goal, Set<String> spare, PetScore.Copy copy) {
            return routes(type, goal, spare, copy, Policy.SCORE);
        }

        private List<PetRoute> routes(String type, Rarity goal, Set<String> spare, PetScore.Copy copy, Policy policy) {
            var result = new ArrayList<PetRoute>();
            var path = UNKNOWN;
            Rarity previous = null;
            for (Rarity tier : Rarity.values()) {
                String key = type + ";" + tier.ordinal();
                var direct = copy != null
                        ? (tier == copy.tier() && copy.eligible() ? start(0, Source.OWN, tier) : UNKNOWN)
                        : spare.contains(key) ? start(0, Source.OWN, tier) : acquire(key, type, tier, policy);
                if (previous != null && path != UNKNOWN) {
                    var step = table.steps().get(type + ";" + previous.ordinal());
                    if (step != null && step.time().toSeconds() <= seconds && taming >= KatPlan.taming(tier)) {
                        int level = copy == null ? 1 : previous == copy.tier() ? copy.level()
                                : new PetLeveling(type, previous).levelAt(copy.xp()).level();
                        long fee = policy.george ? step.coins() : step.discounted(level);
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

        private PetRoute acquire(String key, String type, Rarity tier, Policy policy) {
            boolean george = policy.george;
            boolean market = prices.valuation() != Valuation.NPC;
            double bin = !market ? 0 : george ? prices.purchaseBin(key).orElse(0)
                    : KatPlan.valid(prices.lowestBin(key)).orElse(0);
            var buy = bin > 0 ? start(bin, Source.BUY, tier) : UNKNOWN;
            var craft = UNKNOWN;
            for (var recipe : recipes.producing(key)) {
                if (recipe.kind() == RecipeKind.NPC_SHOP && (market || george) && recipe.requirement().isEmpty()
                        && recipe.inputs().isEmpty() && recipe.coins() > 0 && !key.equals("DOLPHIN;0")) {
                    // Angler Marvin needs a chapter even where the catalogue omits that requirement.
                    buy = buy.cheaper(start(recipe.coins(), Source.NPC, tier));
                } else if (tier == Rarity.LEGENDARY && type.equals(policy.zooPet) && recipe.kind() == RecipeKind.NPC_SHOP
                        && recipe.where().filter("Oringo (NPC)"::equals).isPresent() && recipe.requirement().isEmpty()) {
                    double price = recipe.coins() + materials(recipe.inputs());
                    if (price > 0 && Double.isFinite(price)) buy = buy.cheaper(start(price, Source.NPC, tier));
                } else if (recipe.kind() == RecipeKind.CRAFTING && !recipe.inputs().isEmpty()) {
                    String name = Part.name(type);
                    if (access.petLocked(key, name)) continue;
                    double price = recipe.coins() + materials(recipe.inputs());
                    if (price > 0 && Double.isFinite(price)) craft = craft.cheaper(start(price, Source.CRAFT, tier));
                }
            }
            if (!george && tier == Rarity.COMMON && buy.coins.isPresent()
                    && buy.coins.getAsDouble() <= craft.coins.orElse(0) * 1.05) return buy;
            return buy.cheaper(craft);
        }

        private double materials(List<RecipeStack> parts) {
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
