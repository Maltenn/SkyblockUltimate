package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.Part;
import io.github.maltenn.skyblockultimate.api.item.PetInfo;
import io.github.maltenn.skyblockultimate.api.item.PetLeveling;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.RecipeStack;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.price.AuctionFees;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;

/**
 * One pet's next step at Kat.
 *
 * @param coins Kat's price with this pet's level discount
 * @param cost coins and materials together, empty while a material has no price
 * @param level the level now
 * @param levelAfter the level the same XP makes in the next rarity
 * @param taming the Taming level the step asks for, only while the player's is known to be lower
 * @param boosted whether the pet holds a Tier Boost, which Kat does not take
 * @param profit coins more than selling the pet as it is, for a level 1 pet with prices on both sides
 * @param alternative price of a cheaper replacement while the pet is below level 20
 * @param rough whether the upgraded pet has no one-day median to check its lowest BIN against
 */
record KatPlan(String type, Rarity to, long coins, List<Need> needs, Duration time, OptionalDouble cost, int level,
               int levelAfter, OptionalLong taming, boolean boosted, OptionalDouble profit, OptionalDouble alternative, boolean rough) {
    /** @param stored how many lie in the sacks, empty when unknown */
    record Need(String id, String name, long count, OptionalLong stored) {
        boolean covered() {
            return stored.orElse(0) >= count;
        }
    }

    /** Pets worth Kat's time first, then those without a known profit, then losses, then those she refuses. */
    static final Comparator<KatPlan> BEST = Comparator.comparingInt(KatPlan::group)
            .thenComparing(Comparator.comparingDouble(KatPlan::perDay).reversed())
            .thenComparing(KatPlan::time).thenComparing(KatPlan::type);

    static KatPlan of(PetInfo pet, KatTable.Step step, Prices prices, Optional<SackStock> sacks, OptionalLong taming,
                      double claim) {
        double exp = Double.isFinite(pet.exp()) ? Math.max(0, pet.exp()) : 0;
        int level = new PetLeveling(pet.type(), pet.tier()).levelAt(exp).level();
        int after = new PetLeveling(pet.type(), step.tier()).levelAt(exp).level();
        long coins = step.discounted(level);
        boolean market = prices.valuation() != Valuation.NPC;
        OptionalDouble cost = market ? OptionalDouble.of(coins) : OptionalDouble.empty();
        var needs = new ArrayList<Need>();
        for (RecipeStack part : step.materials()) {
            String name = prices.nameForId(part.key()).orElseGet(() -> Part.name(part.key()));
            var stored = sacks.flatMap(stock -> stock.forItem(part.key())).map(SackStock.Entry::amount);
            needs.add(new Need(part.key(), name, part.count(), stored.map(OptionalLong::of).orElseGet(OptionalLong::empty)));
            var price = material(prices, part.key());
            cost = cost.isPresent() && price.isPresent()
                    ? OptionalDouble.of(cost.getAsDouble() + price.getAsDouble() * part.count()) : OptionalDouble.empty();
        }
        String from = pet.type() + ";" + pet.tier().ordinal();
        var median = valid(prices.averageBin(step.to(), 1));
        // Careful on both sides: the lower price for the upgraded pet, the higher one for what is given up.
        var live = valid(prices.lowestBin(step.to()));
        double ask = Math.max(live.orElse(0), median.orElse(0));
        var alternative = level < 20 && ask > 0 && ask < cost.orElse(0)
                ? OptionalDouble.of(ask) : OptionalDouble.empty();
        double sale = Math.min(live.orElse(Double.POSITIVE_INFINITY),
                median.orElse(Double.POSITIVE_INFINITY));
        double now = Math.max(valid(prices.lowestBin(from)).orElse(0), valid(prices.averageBin(from, 1)).orElse(0));
        // Prices are for a pet of any level, so they say nothing about a trained one.
        var profit = level == 1 && cost.isPresent() && Double.isFinite(sale) && now > 0
                ? OptionalDouble.of(AuctionFees.afterBin(sale, claim) - AuctionFees.afterBin(now, claim) - cost.getAsDouble())
                : OptionalDouble.empty();
        long needed = taming(step.tier());
        return new KatPlan(pet.type(), step.tier(), coins, List.copyOf(needs), step.time(), cost, level, after,
                taming.isPresent() && taming.getAsLong() < needed ? OptionalLong.of(needed) : OptionalLong.empty(),
                pet.heldItem().filter("PET_ITEM_TIER_BOOST"::equals).isPresent(), profit, alternative, median.isEmpty());
    }

    static OptionalDouble material(Prices prices, String key) {
        if (prices.valuation() == Valuation.NPC) return valid(prices.npcSell(key));
        var buy = valid(prices.bazaarBuy(key));
        return buy.isPresent() ? buy : valid(prices.lowestBin(key));
    }

    static OptionalDouble valid(OptionalDouble price) {
        return price.orElse(0) > 0 && Double.isFinite(price.getAsDouble()) ? price : OptionalDouble.empty();
    }

    static long taming(Rarity to) {
        return switch (to) {
            case UNCOMMON -> 1;
            case RARE -> 5;
            case EPIC -> 10;
            case LEGENDARY -> 20;
            case MYTHIC -> 25;
            default -> 0;
        };
    }

    boolean blocked() {
        return boosted || taming.isPresent();
    }

    private int group() {
        if (blocked()) return 3;
        return profit.isEmpty() ? 1 : profit.getAsDouble() > 0 ? 0 : 2;
    }

    /** Profit per day of Kat's one place. A step under a day counts as a day: nobody stands beside her all day. */
    double perDay() {
        return profit.orElse(0) / Math.max(1, time.toSeconds() / 86_400.0);
    }

    String tier() {
        return Part.name(to.name());
    }

    String duration() {
        return duration(time);
    }

    static String duration(Duration time) {
        String text = SkyblockCalendar.countdown(time);
        for (String nothing : List.of(" 0h", " 00m", " 00s")) {
            if (text.endsWith(nothing)) return text.substring(0, text.length() - nothing.length());
        }
        return text;
    }

    String gain() {
        return (rough ? "~" : "") + (profit.orElseThrow() < 0 ? "-" : "+") + Format.coins(Math.round(Math.abs(profit.orElseThrow())));
    }
}
