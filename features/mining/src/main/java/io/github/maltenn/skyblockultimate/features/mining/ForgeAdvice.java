package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.item.Recipe;
import io.github.maltenn.skyblockultimate.api.item.RecipeStack;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What a free Forge slot could earn: the best jobs by coins an hour, and the one that earns most in one run.
 *
 * <p>At the market the material is bought and the product sold at once, after tax. With NPC prices it is what the
 * product sells for more than its material would. A job with any price unknown is left out, never guessed.
 */
record ForgeAdvice(List<Job> best, Job longRun) {
    /** @param need the Heart of the Mountain tier it asks for while the player's own is not known, else 0 */
    record Job(String name, double profit, long seconds, long need) {
        double hourly() {
            return profit * 3600 / seconds;
        }
    }

    static final ForgeAdvice NONE = new ForgeAdvice(List.of(), null);
    private static final int SHOWN = 3;
    /** Nobody comes back every 30 seconds, so an hourly figure for those jobs would be a wish. */
    static final long SHORTEST = 30 * 60;
    /** Sold at once fewer times a week than this, the best buy order is one person's price and soon filled. */
    static final long WEEKLY = 500;
    /** "HotM 5", "HOTM_5", "Heart of the Mountain Tier V". */
    private static final Pattern NEED = Pattern.compile(
            "(?:hotm|heart of the mountain)[ :]*(?:(?:tier|level) *)?(?:(?<number>\\d{1,2})|(?<roman>[ivx]{1,5}))\\b");

    ForgeAdvice {
        best = List.copyOf(best);
    }

    /**
     * @param kept the part of a Bazaar sale that is left after tax
     * @param tier the player's Heart of the Mountain tier, empty while unknown
     * @param speed the part of a job's time that is left with the player's speedups
     */
    static ForgeAdvice of(Collection<Recipe> recipes, Prices prices, double kept, OptionalLong tier, double speed) {
        record Found(Job job, String output) {}
        List<Found> found = new ArrayList<>();
        for (Recipe recipe : recipes) {
            long time = recipe.time().map(t -> t.toSeconds()).orElse(0L);
            if (time < SHORTEST || recipe.outputs().size() != 1) continue;
            long need = recipe.requirement().map(ForgeAdvice::tier).orElse(0L);
            if (tier.isPresent() && need > tier.getAsLong()) continue;
            var profit = profit(recipe, prices, kept);
            if (profit.isEmpty() || profit.getAsDouble() < 1) continue;
            String id = recipe.outputs().getFirst().key();
            String name = prices.nameForId(id).orElseGet(() -> MiningTab.titleCase(id.replace('_', ' ')));
            found.add(new Found(new Job(name, profit.getAsDouble(), Math.max(1, Math.round(time * speed)),
                    tier.isPresent() ? 0 : need), id));
        }
        boolean npc = prices.valuation() == Valuation.NPC;
        // The books are unpacked one by one, so only the leading jobs ask for theirs.
        found.sort(Comparator.comparingDouble((Found f) -> f.job.hourly()).reversed());
        List<Job> best = found.stream().filter(f -> npc || sells(prices, f.output)).limit(SHOWN).map(Found::job).toList();
        if (best.isEmpty()) return NONE;
        found.sort(Comparator.comparingDouble((Found f) -> f.job.profit()).reversed());
        Job run = found.stream().filter(f -> npc || sells(prices, f.output)).findFirst().map(Found::job).orElseThrow();
        return new ForgeAdvice(best, run);
    }

    private static boolean sells(Prices prices, String id) {
        return prices.bazaarBook(id).filter(book -> book.instantSellsWeek() >= WEEKLY).isPresent();
    }

    private static OptionalDouble profit(Recipe recipe, Prices prices, double kept) {
        boolean npc = prices.valuation() == Valuation.NPC;
        double cost = recipe.coins();
        for (RecipeStack input : recipe.inputs()) {
            double each = (npc ? prices.worthOf(input.key()) : prices.bazaarBuy(input.key())).orElse(0);
            if (each <= 0) return OptionalDouble.empty();
            cost += each * input.count();
        }
        RecipeStack output = recipe.outputs().getFirst();
        double each = npc ? prices.worthOf(output.key()).orElse(0) : prices.bazaarSell(output.key()).orElse(0) * kept;
        return each <= 0 ? OptionalDouble.empty() : OptionalDouble.of(each * output.count() - cost);
    }

    /** The Heart of the Mountain tier in a recipe's requirement, 0 when it names none. */
    static long tier(String requirement) {
        Matcher match = NEED.matcher(requirement.toLowerCase(Locale.ROOT).replace('_', ' '));
        if (!match.find()) return 0;
        if (match.group("number") != null) return Long.parseLong(match.group("number"));
        long sum = 0;
        int before = 0;
        for (char c : match.group("roman").toCharArray()) {
            int digit = c == 'i' ? 1 : c == 'v' ? 5 : 10;
            sum += digit > before ? digit - 2L * before : digit;
            before = digit;
        }
        return sum;
    }
}
