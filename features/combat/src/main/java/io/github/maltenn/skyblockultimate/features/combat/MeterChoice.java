package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.combat.SlayerLevels.Tier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Which drop on an RNG meter page is worth choosing. A full meter gives the chosen drop for sure and takes its XP goal
 * off the stored XP, so one XP is worth the price divided by the goal. A boss gives one sure drop at most. The better chance on the way there is not in the
 * numbers: how it works together with Magic Find is unproven. It leaves the order as it is, because every goal is the
 * same number divided by the drop's chance.
 */
final class MeterChoice {
    static final int BEST = 5;
    /** Without coins there is no order of worth: the drops that are hardest to get, soonest first. */
    static final int RAREST = 8;
    private static final int NAME = 22;
    /** Ids that stand for many things: only the name says which. */
    private static final Set<String> MANY = Set.of("", "ENCHANTED_BOOK", "RUNE", "UNIQUE_RUNE", "ATTRIBUTE_SHARD", "POTION", "PET");

    /** One drop as the page offers it. */
    record Offer(String name, String itemId, long stored, long goal, boolean selected) {}

    /** @param perBoss coins a boss adds with this drop chosen, empty without a price */
    private record Pick(Offer offer, long bosses, OptionalDouble perBoss) {}

    private MeterChoice() {}

    /**
     * @param tier what the player fights, null when nothing says so
     * @param xpPerBoss what one such boss adds to the meter
     */
    static Element card(List<Offer> offers, SlayerLevels line, Tier tier, long xpPerBoss, Prices prices, SaleFees fees) {
        if (offers.isEmpty()) return Element.EMPTY;
        // Bosses below Tier III add nothing to a meter.
        if (tier == null) return Ui.card(Ui.header("Worth choosing"), Ui.hint("Slay a Tier III or higher first"));
        boolean coins = prices.valuation() != Valuation.NPC;
        var picks = new ArrayList<Pick>();
        int unpriced = 0;
        int higher = 0;
        Pick chosen = null;
        for (Offer offer : offers) {
            String key = key(offer, line, prices);
            var drop = SlayerDrops.find(line, key);
            double amount = drop.map(d -> d.amount(tier.number())).orElse(1.0);
            // The last boss that is needed only fills the meter: the next one drops it.
            long bosses = offer.stored() >= offer.goal() ? 1
                    : SlayerLevels.bossesNeeded(offer.goal() - offer.stored(), xpPerBoss) + 1;
            var price = coins && amount > 0 ? prices.worthOf(key) : OptionalDouble.empty();
            var pick = new Pick(offer, bosses, price.isEmpty() ? price : OptionalDouble.of(
                    fees.after(prices, key, price.getAsDouble()) * amount * Math.min(1, (double) xpPerBoss / offer.goal())));
            if (offer.selected()) chosen = pick;
            if (amount == 0) higher++;
            else if (coins && price.isEmpty()) unpriced++;
            else picks.add(pick);
        }
        if (coins) picks.sort(Comparator.comparingDouble((Pick pick) -> pick.perBoss().getAsDouble()).reversed());
        else picks.sort(Comparator.comparingLong((Pick pick) -> pick.offer().goal()).reversed());
        List<Pick> shown = new ArrayList<>(picks.subList(0, Math.min(picks.size(), coins ? BEST : RAREST)));
        if (!coins) shown.sort(Comparator.comparingLong(Pick::bosses));
        if (chosen != null && !shown.contains(chosen)) shown.add(chosen);
        if (shown.isEmpty()) return Element.EMPTY;

        List<Element> rows = new ArrayList<>();
        rows.add(coins ? Ui.columnNames("Bosses", "Per boss") : Ui.columnNames("Bosses"));
        for (int i = 0; i < shown.size(); i++) {
            Pick pick = shown.get(i);
            String label = (pick == chosen ? "▶ " : "") + shortName(pick.offer().name());
            var bosses = Ui.value(SlayerTracker.grouped(pick.bosses()));
            if (!coins) {
                rows.add(Ui.columns(label, bosses));
                continue;
            }
            String worth = pick.perBoss().isEmpty() ? "–" : SlayerProfit.signed(rounded(pick.perBoss().getAsDouble()));
            rows.add(Ui.columns(label, bosses, i == 0 && pick.perBoss().isPresent() ? Ui.key(worth) : Ui.value(worth)));
        }
        if (unpriced > 0) rows.add(Ui.hint("No price: " + unpriced));
        if (higher > 0) rows.add(Ui.hint("Only from higher tiers: " + higher));
        return Ui.card(Ui.header(coins ? "Worth choosing" : "Bosses to a sure drop", Ui.value("Tier " + tier.roman())), rows);
    }

    private static long rounded(double coins) {
        return coins < 1000 ? Math.round(coins) : Math.round(coins / 100) * 100;
    }

    /** The price key: the one our drop table knows, else what the item or its name says. */
    private static String key(Offer offer, SlayerLevels line, Prices prices) {
        var named = prices.idForName(offer.name());
        return Stream.concat(Stream.of(offer.itemId()), named.stream())
                .filter(key -> SlayerDrops.find(line, key).isPresent()).findFirst()
                .orElseGet(() -> MANY.contains(offer.itemId()) ? named.orElse("") : offer.itemId());
    }

    /** {@code Enchanted Book (Smite VI)} is {@code Smite VI}: a card beside a menu has little room. */
    static String shortName(String name) {
        String text = ProductNames.withoutIcon(name).strip();
        if (text.startsWith("Enchanted Book (") && text.endsWith(")")) text = text.substring(16, text.length() - 1);
        return text.length() <= NAME ? text : text.substring(0, NAME - 1).strip() + "…";
    }
}
