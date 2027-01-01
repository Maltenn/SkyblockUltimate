package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import static io.github.maltenn.skyblockultimate.features.mining.CorpseLedger.signed;
import static io.github.maltenn.skyblockultimate.features.mining.MiningTab.compact;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

record FossilLedger(FossilLoot.Dig dig, Optional<ChargeTrace.Usage> usage, List<Reward> rewards,
                    long loot, long scrapCost, long dustCoins, long powderCoins,
                    boolean missingCost, boolean missingDust) {
    record Config(String scrapPrice, String dustValue, double powderCoins) {}
    record Reward(String name, long count, long value, boolean priced) {
        boolean fossil() { return name.endsWith(" Fossil"); }
    }

    /** What Researcher Beryl asks for a scrap (NEU-REPO RESEARCHER_BERYL_NPC). It was 500 Fossil Dust. */
    private static final int ESSENCE_PER_SCRAP = 100;

    static FossilLedger quote(FossilLoot.Dig dig, Optional<ChargeTrace.Usage> usage, Prices prices, Config config) {
        // Free scrap waives the expense. Essence can still be exchanged for tradable scrap.
        // Where nobody can trade scrap it is neither a cost nor what the essence is worth.
        boolean trades = !CorpseLedger.npcOnly(prices);
        double unit = CorpseLedger.keyPrice(prices, "SUSPICIOUS_SCRAP", config.scrapPrice().equals("buy"));
        boolean charge = trades && !config.scrapPrice().equals("free");
        boolean exchange = trades && config.dustValue().equals("scrap") && dig.dust() > 0;
        long dust = exchange ? Math.round(dig.dust() * unit / ESSENCE_PER_SCRAP) : 0;
        long powder = Math.round(dig.powder() * config.powderCoins());
        long loot = dust + powder;
        var rewards = new ArrayList<Reward>();
        for (var item : dig.items()) {
            double price = item.name().equals("Enchanted Book") ? 0 : CorpseLedger.priceId(prices, item.name())
                    .map(id -> CorpseLedger.price(prices, id)).orElse(0.0);
            long value = Math.round(price * item.count());
            rewards.add(new Reward(item.name(), item.count(), value, price > 0));
            loot += value;
        }
        rewards.sort(Comparator.comparingLong(Reward::value).reversed());
        return new FossilLedger(dig, usage, List.copyOf(rewards), loot, charge ? Math.round(unit) : 0,
                dust, powder, charge && unit <= 0, exchange && unit <= 0);
    }

    long profit() { return loot - scrapCost; }

    long fossils() {
        return rewards.stream().filter(Reward::fossil).mapToLong(Reward::count).sum();
    }

    boolean partial() {
        return missingCost || missingDust || rewards.stream().anyMatch(r -> !r.priced());
    }

    String net() { return amount(profit(), partial()); }

    /** A known subtotal says so when something has no price. With nothing known there is no number. */
    static String amount(long coins, boolean partial) {
        if (!partial) return signed(coins);
        return coins == 0 ? CorpseLedger.UNKNOWN : signed(coins) + ", some unknown";
    }

    void recordTo(Tracker tracker) {
        tracker.add("excavations", 1);
        tracker.add("scraps_used", 1);
        if (dig.empty()) tracker.add("empty", 1);
        tracker.add("fossils", fossils());
        tracker.add("dust", dig.dust());
        tracker.add("powder", dig.powder());
        usage.ifPresent(u -> {
            tracker.add("charges_used", u.used());
            tracker.add("charges_max", u.max());
            tracker.add("charged_digs", 1);
        });
        tracker.add("loot", loot);
        tracker.add("scrap_cost", scrapCost);
        tracker.add("coins", profit());
        if (powderCoins > 0) tracker.add("powder_coins", powderCoins);
        tracker.add("dust_coins", dustCoins);
        if (missingCost) tracker.add("unpriced.Suspicious Scrap", 1);
        if (missingDust) tracker.add("unpriced.Fossil Essence", dig.dust());
        for (var r : rewards) {
            tracker.add("count." + r.name(), r.count());
            if (r.priced()) tracker.add("item." + r.name(), r.value());
            else tracker.add("unpriced." + r.name(), r.count());
        }
        boolean known = profit() != 0 || !partial();
        if (known && profit() > tracker.label("best").flatMap(SavedNumbers::whole).orElse(Long.MIN_VALUE)) {
            tracker.setLabel("best", Long.toString(profit()));
        }
    }

    String hover(long minimum) {
        var lines = new ArrayList<String>();
        for (var r : rewards) {
            if (r.priced() && r.value() < minimum) continue;
            lines.add(r.name() + (r.count() > 1 ? " ×" + r.count() : "") + "  "
                    + (r.priced() ? compact(r.value()) : "no price"));
        }
        if (missingDust || dustCoins > 0 && dustCoins >= minimum) {
            lines.add("Fossil Essence ×" + dig.dust() + "  " + (missingDust ? "no price" : compact(dustCoins)));
        }
        if (dig.powder() > 0 && powderCoins >= minimum) {
            lines.add("Glacite Powder ×" + dig.powder() + "  " + compact(powderCoins));
        }
        lines.add("Loot " + compact(loot));
        lines.add("Suspicious Scrap " + (missingCost ? "no price" : scrapCost == 0 ? "used" : signed(-scrapCost)));
        lines.add("Net " + net());
        return String.join("\n", lines);
    }
}
