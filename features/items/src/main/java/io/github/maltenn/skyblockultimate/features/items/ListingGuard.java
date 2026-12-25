package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;

/**
 * Whether a BIN price is so far from the market that it is most likely a slip of the finger. It stays
 * silent without a lowest BIN, with old prices and for small sums: one needless question costs more
 * trust than a missed one.
 */
final class ListingGuard {
    /** Below this many coins of loss or fee nothing is asked. */
    static final long SMALL = 100_000;
    /** Auction prices older than this are no reason to stop a click. */
    static final long MAX_AGE_HOURS = 6;
    /** A price this many times the market is an extra digit. */
    static final long FAR_ABOVE = 10;

    /** Source: MarketGuard AuctionSlots.java (name of the button in slot 29), noammaddons AuctionPriceInput.kt; OBSERVED */
    static final TextPattern BUTTON = TextPattern.of("menu.items.create_bin_button",
            "Create BIN Auction", "Create BIN Auction");
    /** Source: MarketGuard SkyBlockItemUtil.java (name of the price icon in slot 31, read live); OBSERVED */
    static final TextPattern PRICE = TextPattern.of("menu.items.create_bin_price",
            "Item price: (?<coins>[0-9]{1,3}(?:,[0-9]{3}){1,5}|[0-9]{1,18}) coins?",
            "Item price: 1,200,000 coins", "Item price: 500 coins");

    private ListingGuard() {}

    static boolean button(String name) {
        return BUTTON.compiled().matcher(name.strip()).matches();
    }

    /** The price the menu shows, on the button or on any other icon. */
    static OptionalLong asked(List<String> button, Optional<Menu> menu) {
        var found = asked(button);
        if (found.isPresent() || menu.isEmpty()) return found;
        for (var item : menu.get().items()) {
            found = asked(List.of(item.name()));
            if (found.isEmpty()) found = asked(item.lore());
            if (found.isPresent()) return found;
        }
        return found;
    }

    private static OptionalLong asked(List<String> lines) {
        for (String line : lines) {
            if (!line.contains("Item price")) continue;
            var match = PRICE.compiled().matcher(line.strip());
            if (match.matches()) return OptionalLong.of(AuctionListing.coins(match));
        }
        return OptionalLong.empty();
    }

    /**
     * @param ask the price of the whole stack
     * @param estimate what one item is worth with its upgrades, when known
     * @param percent ask below this share of the market
     */
    static Optional<String> reason(SkyblockItem item, long ask, Prices prices, OptionalDouble estimate, long percent,
                                   Instant now) {
        if (percent <= 0 || ask <= 0 || FairPrice.staleHours(prices, now, MAX_AGE_HOURS) > 0) return Optional.empty();
        int count = Math.max(1, item.count());
        String key = prices.priceKey(item);
        double lowest = prices.lowestBin(key).orElse(0) * count;
        if (!(lowest > 0) || !Double.isFinite(lowest)) return Optional.empty();
        double usual = prices.averageBin(key, 3).orElse(0) * count;
        // The lower of the two: a price that is falling is no mistake.
        double market = usual > 0 ? Math.min(lowest, usual) : lowest;
        String asks = ", you ask " + Format.coins(ask);
        double npc = prices.npcSell(item.id()).orElse(0) * count;
        if (npc - ask >= SMALL) return Optional.of("an NPC pays " + Format.coins(npc) + asks);
        boolean upgraded = FairPrice.upgraded(item);
        double value = upgraded ? estimate.orElse(0) * count : 0;
        if (value > market) {
            // Upgrades rarely sell for all they cost: count half of them.
            double worth = market + (value - market) / 2;
            if (ask * 100.0 < worth * percent && worth - ask >= SMALL) {
                return Optional.of("with its upgrades it is worth about " + Format.coins(value) + asks);
            }
        }
        if (ask * 100.0 < market * percent && market - ask >= SMALL) {
            return Optional.of((market < lowest ? "it usually sells for " : "lowest BIN is ") + Format.coins(market) + asks);
        }
        double top = Math.max(Math.max(lowest, usual), value);
        double fee = ListingFees.listing(ask, true);
        if (!upgraded && item.pet().isEmpty() && ask >= top * FAR_ABOVE && fee >= SMALL) {
            return Optional.of("lowest BIN is " + Format.coins(lowest) + asks + " and pay " + Format.coins(fee) + " to list");
        }
        return Optional.empty();
    }
}
