package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.estimate.ItemEstimate;
import io.github.maltenn.skyblockultimate.api.estimate.UpgradeTable;
import io.github.maltenn.skyblockultimate.api.estimate.UpgradeValue;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** Stable copy facts, never a quote. The signature distinguishes extras without keeping the stack or its lore. */
record BidCopy(String key, int stars, boolean recombobulated, int count, String tier, boolean extra, int signature) {
    static final BidCopy MIXED = new BidCopy("", 0, false, 1, "", false, 0);
    private static final Set<String> GENERIC = Set.of("", "PET", "ENCHANTED_BOOK", "POTION", "RUNE", "UNIQUE_RUNE", "ATTRIBUTE_SHARD");

    static BidCopy read(SkyblockItem item, Prices prices, ItemUpgrades costs) {
        // Remove the two upgrades the BIN feed can cover. Even an unpriced part makes "over" unsafe.
        SkyblockItem rest = new SkyblockItem(item.id(), Optional.empty(), "", List.of(), 1, item.rarity(), item.type(),
                false, item.reforge(), 0, item.hotPotatoBooks(), item.artOfWar(), item.enchantments(), item.gems(),
                item.unlockedGemSlots(), item.pet(), item.attributes());
        var held = item.pet().flatMap(p -> p.heldItem());
        boolean extra = held.isPresent() || !ItemEstimate.resale(rest, prices, costs).equals(UpgradeValue.NONE);
        int signature = Objects.hash(item.reforge(), item.hotPotatoBooks(), item.artOfWar(), item.enchantments(),
                item.gems(), item.unlockedGemSlots(), item.attribute("gem_types"), held);
        if (!item.attributes().isEmpty()) {
            for (var row : UpgradeTable.load().rows()) {
                Object value = row.value(item);
                if (value != null) signature = 31 * signature + value.hashCode();
            }
        }
        String tier = item.pet().map(p -> p.tier().name().toLowerCase(Locale.ROOT).replace('_', ' ')).orElse("");
        return new BidCopy(prices.copyKey(item), item.stars(), item.recombobulated(), Math.max(1, item.count()), tier, extra, signature);
    }

    /** The same copy read again, or {@link #MIXED}. What counts as an extra can change while prices and costs load. */
    BidCopy and(BidCopy next) {
        boolean either = extra || next.extra;
        BidCopy known = new BidCopy(key, stars, recombobulated, count, tier, either, signature);
        return known.equals(new BidCopy(next.key, next.stars, next.recombobulated, next.count, next.tier, either, next.signature))
                ? known : MIXED;
    }

    /** Resolve the market only now. Special items already have a stable, fully qualified copy key. */
    private String market(Prices prices, String id) {
        if (!key.equals(id)) {
            String nearest = prices.exactKey(key);
            // exactKey can also select a cake year or skin known only from an average.
            if (prices.lowestBin(nearest).isEmpty() && key.startsWith("NEW_YEAR_CAKE;")) return "NEW_YEAR_CAKE";
            if (prices.lowestBin(nearest).isEmpty() && key.contains("@")) return key.substring(0, key.indexOf('@'));
            return nearest;
        }
        SkyblockItem gear = new SkyblockItem(id, Optional.empty(), "", List.of(), count, Optional.empty(), "",
                recombobulated, Optional.empty(), stars, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
        return prices.upgradedKey(gear);
    }

    static String comparison(AuctionBid bid, Prices prices) {
        BidCopy copy = bid.copy;
        if (copy != null && GENERIC.contains(copy.key)) return "";
        String key = copy != null ? copy.market(prices, bid.id)
                : bid.id.isEmpty() ? prices.idForName(bid.item).orElse("") : bid.id;
        if (GENERIC.contains(key)) return "";
        double bin = prices.usualBin(key).orElse(0);
        if (!(bin > 0) || !Double.isFinite(bin)) return "";
        double ratio = bid.top / bin / (copy == null ? 1 : copy.count);
        int stars = key.contains("+10STAR") ? 10 : key.contains("+5STAR") ? 5 : 0;
        boolean recomb = key.endsWith("+RECOMB");
        boolean incomplete = stars == 0 && bid.item.indexOf('✪') >= 0
                || copy != null && (copy.extra || copy.stars > stars || copy.recombobulated && !recomb
                || !copy.key.equals(bid.id) && !copy.key.equals(key));
        if (incomplete && ratio >= 1) return "";
        String basis = bin < prices.lowestBin(key).orElse(0) ? "the usual price" : "lowest BIN";
        String kind = (stars > 0 ? stars + (stars == 5 ? "+" : "") + " stars" : "")
                + (recomb ? (stars > 0 ? ", " : "") + "recombobulated" : "");
        if (copy != null && !copy.tier.isEmpty()) {
            kind = copy.tier + (key.endsWith("+200") ? ", level 200" : key.endsWith("+100") ? ", level 100+" : "")
                    + (key.contains("@") ? ", same skin" : "");
        } else if (key.startsWith("NEW_YEAR_CAKE;")) {
            kind = "year " + key.substring(key.indexOf(';') + 1);
        } else if (kind.isEmpty() && incomplete) {
            kind = "any copy";
        }
        if (kind.equals("recombobulated") && basis.equals("lowest BIN")) basis = "lowest recombobulated BIN";
        else if (!kind.isEmpty()) basis += " (" + kind + ")";
        return Math.abs(Math.round((ratio - 1) * 100)) + (ratio < 1 ? "% under " : "% over ") + basis;
    }
}
