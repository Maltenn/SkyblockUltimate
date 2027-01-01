package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.item.CraftUnlocks;
import io.github.maltenn.skyblockultimate.api.item.ForgeTime;
import io.github.maltenn.skyblockultimate.api.item.Recipe;
import io.github.maltenn.skyblockultimate.api.item.RecipeStack;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What a free Forge slot could earn: the best jobs by coins an hour, and the one that earns most in one run.
 * A finished job keeps its slot until the player comes, so that time counts as part of every job.
 *
 * <p>At the market the material is bought and the product sold at once, after tax. With NPC prices it is what the
 * product sells for more than its material would. A job with any price unknown is left out, never guessed.
 *
 * <p>Our prices say what an item is offered for at the Auction House, not whether anybody buys it. So only the few that
 * were seen selling count ({@link #AUCTIONS}), at the lowest of today's and the usual offers, and only for as many slots
 * as the market takes.
 *
 * @param idle seconds a finished job is counted to wait
 */
record ForgeAdvice(List<Job> best, Job longRun, long idle) {
    /** @param need the Heart of the Mountain tier it asks for while the player's own is not known, else 0
     *  @param auction whether it sells at the Auction House, where the price is an offer and not a sale */
    record Job(String name, double profit, long seconds, long need, boolean auction, String collection) {
        Job(String name, double profit, long seconds, long need) { this(name, profit, seconds, need, false, ""); }

        /** @param wait seconds the finished job lies in its slot */
        double hourly(long wait) { return profit * 3600 / (seconds + wait); }

        double hourly() { return hourly(0); }
    }

    static final ForgeAdvice NONE = new ForgeAdvice(List.of(), null, 0);
    /** Somebody who looks in twice a day finds a job that ended about 6 hours ago. Until we have seen the player's own habit. */
    static final long USUAL_WAIT = 6 * 3600;
    /** Jobs taken out until the habit counts. */
    static final int SEEN = 3;
    private static final int SHOWN = 3;
    /** Nobody comes back every 30 seconds, so an hourly figure for those jobs would be a wish. */
    static final long SHORTEST = 30 * 60;
    /** Sold at once fewer times a week than this, the best buy order is one person's price and soon filled. */
    static final long WEEKLY = 500;
    /**
     * Forge items seen selling at the Auction House, with the slots worth filling at a time. Counted in Hypixel's public
     * list of ended auctions: docs/mining.md.
     */
    static final Map<String, Integer> AUCTIONS = Map.of("GEMSTONE_CHAMBER", 3, "FORGE_TRAVEL_SCROLL", 1,
            "BASE_CAMP_TRAVEL_SCROLL", 1, "POLISHED_TOPAZ_ROD", 1);
    /** "HotM 5", "HOTM_5", "Heart of the Mountain Tier V". */
    private static final Pattern NEED = Pattern.compile(
            "(?:hotm|heart of the mountain)[ :]*(?:(?:tier|level) *)?(?:(?<number>\\d{1,2})|(?<roman>[ivx]{1,5}))\\b");

    ForgeAdvice {
        best = List.copyOf(best);
    }

    /** The habit out of the last waits, in seconds. The middle one: a week away says nothing about the other days. */
    static long wait(List<Long> waits) {
        if (waits.size() < SEEN) return USUAL_WAIT;
        return waits.stream().sorted().skip((waits.size() - 1) / 2).findFirst().orElseThrow();
    }

    /** By the clock alone, for a player who stands beside the Forge. */
    static ForgeAdvice of(Collection<Recipe> recipes, Prices prices, double kept, OptionalLong tier, double speed) {
        return of(recipes, prices, new SaleFees(true, 1 - kept, 0), tier, speed, 0, List.of());
    }

    static ForgeAdvice of(Collection<Recipe> recipes, Prices prices, SaleFees fees, OptionalLong tier, double speed, long wait,
                          Collection<String> running) {
        return of(recipes, prices, fees, tier, speed, wait, running, PlayerProgress.NONE);
    }

    /**
     * @param fees what the player's sales cost
     * @param tier the player's Heart of the Mountain tier, empty while unknown
     * @param speed the part of a job's time that is left with the player's speedups
     * @param wait seconds until the player takes a finished job out
     * @param running names of what is in the Forge now, finished or not
     */
    static ForgeAdvice of(Collection<Recipe> recipes, Prices prices, SaleFees fees, OptionalLong tier, double speed, long wait,
                          Collection<String> running, PlayerProgress progress) {
        record Found(Job job, String output) {}
        List<Found> found = new ArrayList<>();
        boolean npc = prices.valuation() == Valuation.NPC;
        for (Recipe recipe : recipes) {
            long time = recipe.time().map(t -> t.toSeconds()).orElse(0L);
            if (time < SHORTEST || recipe.outputs().size() != 1) continue;
            long need = recipe.requirement().map(ForgeAdvice::tier).orElse(0L);
            if (tier.isPresent() && need > tier.getAsLong()) continue;
            String id = recipe.outputs().getFirst().key();
            String collection = "";
            var unlock = CraftUnlocks.collection(id);
            if (unlock.isPresent()) {
                var required = unlock.get();
                var now = progress.collection(required.collection(), required.category());
                if (now.isEmpty()) collection = required.text();
                else if (!required.met(now.get())) continue;
            }
            boolean auction = !npc && prices.bazaarSell(id).isEmpty();
            if (auction && !AUCTIONS.containsKey(id)) continue;
            var profit = profit(recipe, prices, fees, auction);
            if (profit.isEmpty() || profit.getAsDouble() < 1) continue;
            String name = prices.nameForId(id).orElseGet(() -> MiningTab.titleCase(id.replace('_', ' ')));
            if (auction && running.stream().filter(name::equalsIgnoreCase).count() >= AUCTIONS.get(id)) continue;
            found.add(new Found(new Job(name, profit.getAsDouble(), ForgeTime.seconds(time, speed),
                    tier.isPresent() ? 0 : need, auction, collection), id));
        }
        // The books are unpacked one by one, so only the leading jobs ask for theirs.
        found.sort(Comparator.comparingDouble((Found f) -> f.job.hourly(wait)).reversed());
        List<Job> best = found.stream().filter(f -> npc || f.job.auction() || sells(prices, f.output)).limit(SHOWN).map(Found::job).toList();
        if (best.isEmpty()) return NONE;
        found.sort(Comparator.comparingDouble((Found f) -> f.job.profit()).reversed());
        Job run = found.stream().filter(f -> npc || f.job.auction() || sells(prices, f.output)).findFirst().map(Found::job).orElseThrow();
        return new ForgeAdvice(best, run, wait);
    }

    private static boolean sells(Prices prices, String id) {
        return prices.bazaarBook(id).filter(book -> book.instantSellsWeek() >= WEEKLY).isPresent();
    }

    private static OptionalDouble profit(Recipe recipe, Prices prices, SaleFees fees, boolean auction) {
        boolean npc = prices.valuation() == Valuation.NPC;
        double cost = recipe.coins();
        for (RecipeStack input : recipe.inputs()) {
            double each = (npc ? prices.worthOf(input.key()) : prices.bazaarBuy(input.key())).orElse(0);
            if (each <= 0) return OptionalDouble.empty();
            cost += each * input.count();
        }
        RecipeStack output = recipe.outputs().getFirst();
        double each = npc ? prices.worthOf(output.key()).orElse(0)
                : auction ? fees.afterBin(offer(prices, output.key())) : fees.afterBazaar(prices.bazaarSell(output.key()).orElse(0));
        return each <= 0 ? OptionalDouble.empty() : OptionalDouble.of(each * output.count() - cost);
    }

    /** What one is offered for on a poor day, 0 while the usual price is unknown: one lone offer proves nothing. */
    private static double offer(Prices prices, String id) {
        double day = prices.averageBin(id, 1).orElse(0), days = prices.averageBin(id, 3).orElse(0);
        return Math.min(prices.lowestBin(id).orElse(0), Math.min(day, days));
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
