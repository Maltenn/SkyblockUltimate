package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.Optional;
import java.util.regex.Matcher;

record AuctionListing(int slot, SkyblockItem item, long price, Kind kind) {
    enum Kind { BIN, BID }

    // The amount patterns cap the number of digits at 18.
    static long coins(Matcher match) {
        return Long.parseLong(match.group("coins").replace(",", ""));
    }

    static Optional<AuctionListing> read(int slot, SkyblockItem item) {
        AuctionListing starting = null;
        for (String raw : item.lore()) {
            String line = raw.strip();
            var bin = AuctionComparePatterns.BIN.compiled().matcher(line);
            if (bin.matches()) return valid(slot, item, coins(bin), Kind.BIN);
            var bid = AuctionComparePatterns.BID.compiled().matcher(line);
            if (bid.matches()) {
                var listing = valid(slot, item, coins(bid), Kind.BID);
                if (bid.group("kind").equals("Top bid")) return listing;
                starting = listing.orElse(null);
            }
        }
        return Optional.ofNullable(starting);
    }

    private static Optional<AuctionListing> valid(int slot, SkyblockItem item, long price, Kind kind) {
        return price > 0 && price <= 50_000_000_000L
                ? Optional.of(new AuctionListing(slot, item, price, kind)) : Optional.empty();
    }
}
