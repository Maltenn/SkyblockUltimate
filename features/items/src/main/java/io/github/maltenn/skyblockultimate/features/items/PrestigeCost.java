package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.EssenceCosts;
import io.github.maltenn.skyblockultimate.api.estimate.ItemEstimate;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.Prestige;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.UpgradeCost;
import io.github.maltenn.skyblockultimate.api.price.AuctionFees;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;

/** The remaining stars and one prestige, compared with replacing this piece. */
record PrestigeCost(String tier, List<List<UpgradeCost>> rows) {
    // Hypixel's item list omits the blacksmith's fees. See docs/prices.md for the per-star source.
    private static final int[] STAR_FEES = {0, 0, 0, 10_000, 25_000, 50_000, 100_000, 250_000, 500_000, 1_000_000};

    static PrestigeCost of(SkyblockItem item, List<List<UpgradeCost>> levels, Prestige prestige, Prices prices) {
        String next = prestige.nextId();
        String prefix = next.substring(0, Math.max(0, next.indexOf('_')));
        int fee = switch (prefix) {
            case "HOT" -> 2_000_000;
            case "BURNING" -> 5_000_000;
            case "FIERY" -> 10_000_000;
            case "INFERNAL" -> 20_000_000;
            default -> 0;
        };
        boolean kuudra = fee > 0 && levels.size() == STAR_FEES.length
                && prestige.costs().stream().anyMatch(c -> c.id().equals("KUUDRA_TEETH"));
        String tier = kuudra ? Essence.name(prefix) : prices.nameForId(next).orElseGet(() -> Essence.name(next));
        List<List<UpgradeCost>> rows = new ArrayList<>();
        for (int i = Math.max(0, item.stars()); i < levels.size(); i++) {
            append(rows, levels.get(i), kuudra ? STAR_FEES[i] : 0);
        }
        append(rows, prestige.costs(), kuudra ? fee : 0);
        return new PrestigeCost(tier, rows);
    }

    private static void append(List<List<UpgradeCost>> rows, List<UpgradeCost> row, int fee) {
        rows.add(row);
        if (fee > 0 && row.stream().noneMatch(c -> c.kind() == UpgradeCost.Kind.COINS)) {
            rows.add(List.of(new UpgradeCost(UpgradeCost.Kind.COINS, UpgradeCost.COINS, fee)));
        }
    }

    static OptionalDouble replacement(SkyblockItem item, String next, ItemUpgrades upgrades, Prices prices,
                                      double claim) {
        if (MuseumTooltip.bound(item) || MuseumTooltip.donated(item)
                || blocked(item.id(), upgrades) || blocked(next, upgrades)) return OptionalDouble.empty();
        double bin = prices.cleanBin(next).filter(b -> b.coins() > 0).map(Prices.CleanBin::coins)
                .orElseGet(() -> prices.lowestBin(next).orElse(0));
        if (bin <= 0) return OptionalDouble.empty();
        var estimate = ItemEstimate.of(item, prices, upgrades);
        if (estimate.isEmpty()) return OptionalDouble.empty();
        // Stars reset. We cannot establish what other upgrades carry over, so give neither route credit for them.
        double sale = estimate.get().base().coins() + estimate.get().lines().stream()
                .filter(line -> line.key().equals("stars")).mapToDouble(ItemEstimate.Line::coins).sum();
        return OptionalDouble.of(bin - AuctionFees.afterBin(sale, claim));
    }

    private static boolean blocked(String id, ItemUpgrades upgrades) {
        return !upgrades.auctionable(id).orElse(true) || !upgrades.tradeable(id).orElse(true)
                || upgrades.soulbound(id).isPresent();
    }

    String comparison(Prices prices, OptionalDouble buy) {
        var quote = EssenceCosts.quote(rows, prices, true);
        String raise = "raise " + quote.display();
        String label = "To " + tier + ": ";
        if (buy.isEmpty()) return label + raise;
        double net = buy.getAsDouble();
        String replace = net < 0 ? "buy, keep ~" + Format.coins(-net) : "buy ~" + Format.coins(net);
        replace += " after selling this";
        if (quote.coins() > 0 && net <= quote.coins() * .9) return label + replace + " (cheaper) · " + raise;
        if (!quote.unknown() && quote.coins() <= net * .9) raise += " (cheaper)";
        return label + raise + " · " + replace;
    }
}
