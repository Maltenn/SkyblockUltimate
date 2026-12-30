package io.github.maltenn.skyblockultimate.api.price;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Item prices, all from keyless public sources and cached, so every method is a quick lookup that
 * may be called while drawing. Prices are per single item; multiply by the stack count yourself.
 * A price that is unknown (no source has it yet, or the item is not sold there) is empty.
 */
@Experimental
public interface Prices {
    /** Revision of the item names used for search. */
    @Experimental
    default long catalogVersion() { return 0; }

    @Experimental
    default Valuation valuation() {
        return Valuation.MARKET;
    }

    /** Display worth per item. Loss guards must use value instead. */
    @Experimental
    default OptionalDouble worth(SkyblockItem item) {
        return valuation() == Valuation.NPC ? npcWorth(item.id()) : value(item);
    }

    @Experimental
    default OptionalDouble worthOf(String priceKey) {
        return valuation() == Valuation.NPC ? npcWorth(priceKey) : valueOf(priceKey);
    }

    private OptionalDouble npcWorth(String id) {
        var price = npcSell(id);
        return price.orElse(0) > 0 ? price : OptionalDouble.empty();
    }

    /** Bazaar instant-buy price (what buying one right now costs). */
    OptionalDouble bazaarBuy(String productId);

    /** Bazaar instant-sell price (what selling one right now gives, before tax). */
    OptionalDouble bazaarSell(String productId);

    /** Lowest Buy It Now price on the Auction House, by price key (see {@link #priceKey}). */
    OptionalDouble lowestBin(String priceKey);

    /**
     * The typical lowest BIN over the last day ({@code days} 1) or three days ({@code days} 3): the
     * median of hourly lowest BINs, so a single snipe or manipulated listing barely moves it. Empty
     * for other spans and for keys with too little history.
     */
    default OptionalDouble averageBin(String priceKey, int days) {
        return OptionalDouble.empty();
    }

    /**
     * The lowest Buy It Now price among copies with no upgrades on them, with how many of those are
     * listed. Empty while the price source does not publish it; {@link #lowestBin} is then the
     * lowest of <em>any</em> copy and must be called that.
     */
    @Experimental
    default Optional<CleanBin> cleanBin(String priceKey) {
        return Optional.empty();
    }

    /**
     * @param coins the lowest price
     * @param listings how many clean copies are listed
     */
    @Experimental
    record CleanBin(double coins, int listings) {
    }

    /** What an NPC pays for one. */
    OptionalDouble npcSell(String skyblockId);

    /**
     * What the Motes Grubber pays for one, before the player's own sell bonus, from Hypixel's
     * item list; empty when the list has no Motes price or has not loaded.
     */
    default OptionalDouble motesSell(String skyblockId) {
        return OptionalDouble.empty();
    }

    /**
     * The key an item is priced under. Usually its SkyBlock id; enchanted books become
     * {@code ENCHANTMENT_<NAME>_<LEVEL>}, pets {@code <TYPE>;<tier index>} (as the Auction House
     * groups them), runes {@code <RUNE>_RUNE;<level>}, potions {@code POTION_<NAME>;<level>}.
     */
    String priceKey(SkyblockItem item);

    /**
     * The key for the auction price of copies just like this one, where the price job tells them apart: a New Year Cake by
     * its year ({@code NEW_YEAR_CAKE;441}) and a pet by its skin ({@code LION;4@LION_WHITE}). While none like it was
     * listed lately, and for everything else, this is {@link #priceKey}: then the price is of any year or skin.
     */
    @Experimental
    default String exactKey(SkyblockItem item) {
        String key = priceKey(item);
        String exact = item.pet().isPresent()
                ? item.pet().get().skin().map(skin -> key + "@" + skin.toUpperCase(Locale.ROOT)).orElse(key)
                : key.equals("NEW_YEAR_CAKE")
                        ? item.number("new_years_cake").map(year -> key + ";" + year.intValue()).orElse(key) : key;
        return exact.equals(key) || lowestBin(exact).isPresent() || averageBin(exact, 3).isPresent() ? exact : key;
    }

    /**
     * The key for the lowest BIN of copies at least as good as this one: with a Recombobulator if it has one
     * ({@code REAPER_ORB+RECOMB}), with five or ten stars if it has them ({@code HYPERION+5STAR},
     * {@code HYPERION+5STAR+RECOMB}). {@link #lowestBin} of a plain key is the cheapest copy of any kind, often far below.
     * Where no such copy is listed this is {@link #exactKey}. Other upgrades are not told apart.
     */
    @Experimental
    default String upgradedKey(SkyblockItem item) {
        String best = exactKey(item);
        String id = item.id().toUpperCase(Locale.ROOT);
        if (item.pet().isPresent() || !best.equals(id)) return best;
        double price = lowestBin(best).orElse(0);
        for (String recombobulated : item.recombobulated() ? new String[] {"+RECOMB", ""} : new String[] {""}) {
            for (int stars : new int[] {10, 5, 0}) {
                if (item.stars() < stars) continue;
                String key = id + (stars > 0 ? "+" + stars + "STAR" : "") + recombobulated;
                double each = lowestBin(key).orElse(0);
                // Every such list holds this item's rivals, so the highest of them is the closest.
                if (each > price) {
                    best = key;
                    price = each;
                }
            }
        }
        return best;
    }

    /**
     * One coin value for one of this item: the Bazaar instant-sell price for Bazaar products, else
     * the lowest BIN (by {@link #exactKey}), else the NPC price.
     */
    OptionalDouble value(SkyblockItem item);

    /**
     * The value of one item by price key, the same order as {@link #value}: Bazaar instant sell,
     * else lowest BIN, else NPC. For drops known only by name, see {@link #idForName}.
     */
    default OptionalDouble valueOf(String priceKey) {
        OptionalDouble price = bazaarSell(priceKey);
        if (price.isEmpty()) {
            price = lowestBin(priceKey);
        }
        return price.isPresent() ? price : npcSell(priceKey);
    }

    /**
     * The SkyBlock id of an item by its display name, without colour codes and in any letter case
     * ({@code Scythe Blade} to {@code SCYTHE_BLADE}), from Hypixel's item list. Empty when unknown or
     * before the list has loaded.
     */
    default Optional<String> idForName(String displayName) {
        return Optional.empty();
    }

    /** Clean display name from Hypixel's item list, when available. */
    default Optional<String> nameForId(String skyblockId) {
        return Optional.empty();
    }

    /** Every known item's clean display name by SkyBlock id, empty before the list has loaded. */
    @Experimental
    default Map<String, String> itemNames() {
        return Map.of();
    }

    /** When Bazaar prices were last refreshed. */
    Optional<Instant> bazaarUpdated();

    /** Schedule for our Bazaar download, which runs only on SkyBlock. The next time may have passed. */
    @Experimental
    default Optional<Refresh> bazaarRefresh() {
        return Optional.empty();
    }

    /** A failed download stays marked through the retry until a download succeeds. */
    @Experimental
    record Refresh(Instant next, boolean downloading, boolean failed) {}

    /** When the lowest BIN prices were read from the Auction House, which can be hours before our download. */
    Optional<Instant> lowestBinUpdated();

    /** Latest depth if known. A quick lookup, safe on the client thread; copies at most a few hundred points. */
    @Experimental
    default Optional<BazaarBook> bazaarBook(String productId) {
        return Optional.empty();
    }

    /**
     * Local samples oldest first, skipping missing slots, empty if unknown.
     * A quick lookup, safe on the client thread; copies at most a few hundred points.
     */
    @Experimental
    default List<PricePoint> bazaarHistory(String productId, Duration span) {
        return List.of();
    }
}
