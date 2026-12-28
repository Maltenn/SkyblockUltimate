package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import java.util.Map;
import java.util.OptionalDouble;

/**
 * What one item of a minion brings on a market. A raw crop or log counts as 1/160 of the enchanted item it is sold as:
 * buy orders for the raw one can pay next to nothing, and its offers hardly sell. An NPC that pays more counts instead.
 */
record MinionPrice(double coins, Market market) {
    enum Market { NPC, BAZAAR, AUCTION }

    private static final int COMPACTED = 160;
    private static final Map<String, String> ENCHANTED = Map.ofEntries(
            Map.entry("WHEAT", "ENCHANTED_WHEAT"), Map.entry("SEEDS", "ENCHANTED_SEEDS"),
            Map.entry("CARROT_ITEM", "ENCHANTED_CARROT"), Map.entry("POTATO_ITEM", "ENCHANTED_POTATO"),
            Map.entry("PUMPKIN", "ENCHANTED_PUMPKIN"), Map.entry("MELON", "ENCHANTED_MELON"),
            Map.entry("SUGAR_CANE", "ENCHANTED_SUGAR"), Map.entry("CACTUS", "ENCHANTED_CACTUS_GREEN"),
            Map.entry("INK_SACK:3", "ENCHANTED_COCOA"), Map.entry("NETHER_STALK", "ENCHANTED_NETHER_STALK"),
            Map.entry("RED_MUSHROOM", "ENCHANTED_RED_MUSHROOM"),
            Map.entry("BROWN_MUSHROOM", "ENCHANTED_BROWN_MUSHROOM"),
            Map.entry("DOUBLE_PLANT", "ENCHANTED_SUNFLOWER"), Map.entry("LOG", "ENCHANTED_OAK_LOG"),
            Map.entry("LOG:1", "ENCHANTED_SPRUCE_LOG"), Map.entry("LOG:2", "ENCHANTED_BIRCH_LOG"),
            Map.entry("LOG:3", "ENCHANTED_JUNGLE_LOG"), Map.entry("LOG_2", "ENCHANTED_ACACIA_LOG"),
            Map.entry("LOG_2:1", "ENCHANTED_DARK_OAK_LOG"));

    /** The best sale of one item, before fees, or null when nobody is known to buy it. {@code offer}: as a sell offer. */
    static MinionPrice of(Prices prices, String id, boolean offer) {
        String enchanted = ENCHANTED.get(id);
        double compacted = enchanted == null ? 0 : bazaar(prices, enchanted, offer).orElse(0) / COMPACTED;
        // The offer for a raw crop or log only counts while the enchanted one is unknown.
        double raw = bazaar(prices, id, offer && compacted <= 0).orElse(0);
        double bazaar = Math.max(raw, compacted);
        double npc = prices.npcSell(id).orElse(0);
        if (bazaar > 0) return npc > bazaar ? new MinionPrice(npc, Market.NPC) : new MinionPrice(bazaar, Market.BAZAAR);
        double bin = prices.lowestBin(id).orElse(0);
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
