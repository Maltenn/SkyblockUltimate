package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.price.MeterRanking;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.combat.SlayerLevels.Tier;
import java.util.List;
import java.util.OptionalDouble;
import java.util.stream.Stream;

/**
 * Which drop on an RNG meter page is worth choosing. A full meter gives the chosen drop for sure and takes its XP goal
 * off the stored XP, so one XP is worth the price divided by the goal. A boss gives one sure drop at most. The better chance on the way there is not in the
 * numbers: how it works together with Magic Find is unproven. It leaves the order as it is, because every goal is the
 * same number divided by the drop's chance.
 */
final class MeterChoice {
    /** One drop as the page offers it. */
    record Offer(String name, String itemId, long stored, long goal, boolean selected) {}

    private MeterChoice() {}

    /**
     * @param tier what the player fights, null when nothing says so
     * @param xpPerBoss what one such boss adds to the meter
     */
    static Element card(List<Offer> offers, SlayerLevels line, Tier tier, long xpPerBoss, Prices prices, SaleFees fees) {
        if (offers.isEmpty()) return Element.EMPTY;
        // Bosses below Tier III add nothing to a meter.
        if (tier == null) return Ui.card(Ui.header("Worth choosing"), Ui.hint("Slay a Tier III or higher first"));
        var ranking = new MeterRanking(prices, fees);
        int higher = 0;
        for (Offer offer : offers) {
            String key = key(offer, line, prices);
            var drop = SlayerDrops.find(line, key);
            double amount = drop.map(d -> d.amount(tier.number())).orElse(1.0);
            // The last boss that is needed only fills the meter: the next one drops it.
            long bosses = offer.stored() >= offer.goal() ? 1
                    : SlayerLevels.bossesNeeded(offer.goal() - offer.stored(), xpPerBoss) + 1;
            ranking.add(offer.name(), key, offer.goal(), bosses, offer.selected(), amount, xpPerBoss, OptionalDouble.of(0));
            if (amount == 0) higher++;
        }
        if (!ranking.hasRows()) return Element.EMPTY;
        return ranking.card("Bosses", "Per boss", "Bosses to a sure drop", Ui.value("Tier " + tier.roman()),
                higher == 0 ? List.of() : List.of(Ui.hint("Only from higher tiers: " + higher)));
    }

    /** The price key: the one our drop table knows, else what the item or its name says. */
    private static String key(Offer offer, SlayerLevels line, Prices prices) {
        var named = prices.idForName(offer.name());
        return Stream.concat(Stream.of(offer.itemId()), named.stream())
                .filter(key -> SlayerDrops.find(line, key).isPresent()).findFirst()
                .orElseGet(() -> MeterRanking.priceKey(offer.itemId(), named.orElse("")));
    }

    /** {@code Enchanted Book (Smite VI)} is {@code Smite VI}: a card beside a menu has little room. */
    static String shortName(String name) {
        return MeterRanking.shortName(name);
    }
}
