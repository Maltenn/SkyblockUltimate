package io.github.maltenn.skyblockultimate.features.items;

import java.util.*;

record BrowseFilter(long discount, long max, boolean hideUncertain, Set<String> ignored, long minutes) {
    enum Reason { KEEP, DISCOUNT, PRICE, UNCERTAIN, SELLER, ENDING }

    static Set<String> sellers(String names) {
        var result = new HashSet<String>();
        for (String name : names.toLowerCase(Locale.ROOT).split("[,;\\s]+")) {
            if (!name.isBlank()) result.add(name);
        }
        return Set.copyOf(result);
    }

    Reason check(BrowseMemory.Entry entry, FairPrice.Verdict verdict, long now) {
        var listing = entry.listing();
        if (max > 0 && listing.price() > max) return Reason.PRICE;
        if (hideUncertain && verdict.uncertain()) return Reason.UNCERTAIN;
        if (discount > 0 && -verdict.percent() < discount) return Reason.DISCOUNT;
        if (!entry.seller().isEmpty() && ignored.contains(entry.seller().toLowerCase(Locale.ROOT))) {
            return Reason.SELLER;
        }
        if (minutes > 0 && listing.kind() == AuctionListing.Kind.BID && entry.end() > now + minutes * 60) {
            return Reason.ENDING;
        }
        return Reason.KEEP;
    }
}
