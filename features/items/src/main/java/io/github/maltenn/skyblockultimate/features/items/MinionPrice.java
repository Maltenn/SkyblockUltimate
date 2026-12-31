package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import java.util.OptionalDouble;

/**
 * What one item of a minion brings on a market. A raw item counts as its share of the enchanted item it is sold as, 1/160
 * for most: buy orders for the raw one can pay next to nothing, and its offers hardly sell. An NPC that pays more counts
 * instead.
 */
record MinionPrice(double coins, Market market) {
    enum Market { NPC, BAZAAR, AUCTION }

    /** The best sale of one item, before fees, or null when nobody is known to buy it. {@code offer}: as a sell offer. */
    static MinionPrice of(Prices prices, String id, boolean offer) {
        // Only the first step up, which everybody can craft by hand.
        var enchanted = MinionFacts.up(id).filter(form -> MinionFacts.units(id) == 1);
        double compacted = enchanted.map(form -> bazaar(prices, form.item(), offer).orElse(0) / form.count()).orElse(0.0);
        // The offer for a raw item only counts while the enchanted one is unknown.
        double raw = bazaar(prices, id, offer && compacted <= 0).orElse(0);
        double bazaar = Math.max(raw, compacted);
        double npc = prices.npcSell(id).orElse(0);
        if (bazaar > 0) return npc > bazaar ? new MinionPrice(npc, Market.NPC) : new MinionPrice(bazaar, Market.BAZAAR);
        double bin = CraftCost.usual(prices, id).orElse(0);
        if (bin > 0) return npc > bin ? new MinionPrice(npc, Market.NPC) : new MinionPrice(bin, Market.AUCTION);
        return npc > 0 ? new MinionPrice(npc, Market.NPC) : null;
    }

    private static OptionalDouble bazaar(Prices prices, String id, boolean offer) {
        return offer ? prices.bazaarBuy(id) : prices.bazaarSell(id);
    }

    double after(SaleFees fees) {
        return switch (market) {
            case NPC -> coins;
            case BAZAAR -> fees.afterBazaar(coins);
            case AUCTION -> fees.afterBin(coins);
        };
    }
}
