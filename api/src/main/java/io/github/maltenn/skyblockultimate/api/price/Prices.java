package io.github.maltenn.skyblockultimate.api.price;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.item.PetLeveling;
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
     * Cheapest listed copy for use, with or without upgrades. The feeds refresh separately, so
     * either can be lower. Look up only the requested key, preserving any tier, level or year.
     * For resale estimates use {@link #usualClean} or {@link #usualBin} instead.
     */
    @Experimental
    default OptionalDouble purchaseBin(String priceKey) {
        double any = lowestBin(priceKey).orElse(0);
        double bare = cleanBin(priceKey).map(CleanBin::coins).orElse(0.0);
        if (bare > 0 && Double.isFinite(bare) && (!(any > 0) || bare < any)) return OptionalDouble.of(bare);
        return any > 0 && Double.isFinite(any) ? OptionalDouble.of(any) : OptionalDouble.empty();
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
     * What this copy is, as far as the price job tells copies apart: a New Year Cake with its year
     * ({@code NEW_YEAR_CAKE;441}), a pet with its skin and with having reached level 100 or 200
     * ({@code LION;4@LION_WHITE+100}). Always the same for the same item, listed or not, so it is the key to remember an
     * item by: {@link #valueOf} and {@link #exactKey(String)} find the nearest copies that have a price. For everything
     * else this is {@link #priceKey}.
     */
    @Experimental
    default String copyKey(SkyblockItem item) {
        String key = priceKey(item);
        if (item.pet().isEmpty()) {
            return key.equals("NEW_YEAR_CAKE")
                    ? item.number("new_years_cake").map(year -> key + ";" + year.intValue()).orElse(key) : key;
        }
        var pet = item.pet().get();
        int level = pet.level().orElse(1);
        if (Double.isFinite(pet.exp()) && pet.exp() > 0) {
            level = Math.max(level, new PetLeveling(pet.type(), pet.tier()).levelAt(pet.exp()).level());
        }
        return key + pet.skin().filter(skin -> !skin.isBlank()).map(skin -> "@" + skin.toUpperCase(Locale.ROOT)).orElse("")
                + (level >= 200 ? "+200" : level >= 100 ? "+100" : "");
    }

    /**
     * The key for the auction price of copies just like this one ({@link #copyKey}), or of the nearest ones while none like
     * it was listed lately: then the price is of any year, skin or level.
     */
    @Experimental
    default String exactKey(SkyblockItem item) {
        return exactKey(copyKey(item));
    }

    /** {@link #exactKey(SkyblockItem)} for a remembered {@link #copyKey}; any other key comes back as it is. */
    @Experimental
    default String exactKey(String copyKey) {
        if (copyKey.startsWith("NEW_YEAR_CAKE;")) return known(copyKey) ? copyKey : "NEW_YEAR_CAKE";
        int skin = copyKey.indexOf('@');
        int step = copyKey.lastIndexOf('+');
        if (copyKey.indexOf(';') < 0 || skin < 0 && step < 0) return copyKey;
        String like = step < 0 ? copyKey : copyKey.substring(0, step);
        String plain = skin < 0 ? like : copyKey.substring(0, skin);
        if (step < 0) return known(like) ? like : plain;
        String best = "";
        double price = 0;
        for (String key : List.of(copyKey, like + "+100", plain + copyKey.substring(step), plain + "+100", like, plain)) {
            double each = usualBin(key).orElse(0);
            // This pet would be among the copies of every one of these lists, so the highest of them is the closest.
            if (each > price) {
                best = key;
                price = each;
            }
        }
        return !best.isEmpty() ? best : known(copyKey) ? copyKey : plain;
    }

    private boolean known(String key) {
        return lowestBin(key).isPresent() || averageBin(key, 3).isPresent();
    }

    /**
     * What one is worth at the Auction House: the lowest BIN, or the usual price of the last days when the lowest BIN is
     * more than twice that. When the last ordinary copy sells, the lowest BIN is what one seller dreams of: a Bait Ring
     * stood at 300M on 2026-12-30, usually 460k.
     */
    @Experimental
    default OptionalDouble usualBin(String priceKey) {
        OptionalDouble lowest = lowestBin(priceKey);
        if (lowest.isEmpty()) return lowest;
        double usual = Math.max(averageBin(priceKey, 1).orElse(0), averageBin(priceKey, 3).orElse(0));
        return usual > 0 && lowest.getAsDouble() > 2 * usual ? OptionalDouble.of(usual) : lowest;
    }

    /**
     * What one without upgrades is worth at the Auction House: {@link #cleanBin}, unless that is more than twice
     * {@link #usualBin}. Then nobody but a dreamer sells a plain one, and a copy with upgrades costs less than half: the
     * only plain Giant Cleaver stood at 250M on 2026-12-30, others from 6.7M.
     */
    @Experimental
    default OptionalDouble usualClean(String priceKey) {
        OptionalDouble usual = usualBin(priceKey);
        double clean = cleanBin(priceKey).map(CleanBin::coins).orElse(0.0);
        return clean > 0 && (usual.isEmpty() || clean <= 2 * usual.getAsDouble()) ? OptionalDouble.of(clean) : usual;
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
     * the auction price ({@link #usualBin} by {@link #exactKey}), else the NPC price.
     */
    OptionalDouble value(SkyblockItem item);

    /**
     * The value of one item by price key, the same order as {@link #value}: Bazaar instant sell,
     * else {@link #usualBin}, else NPC. A {@link #copyKey} finds the nearest copies. For drops known only by name, see {@link #idForName}.
     */
    default OptionalDouble valueOf(String priceKey) {
        OptionalDouble price = bazaarSell(priceKey);
        if (price.isEmpty()) {
            price = usualBin(exactKey(priceKey));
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
