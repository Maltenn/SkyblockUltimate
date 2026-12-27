package io.github.maltenn.skyblockultimate.features.items;

import java.util.OptionalDouble;
import java.util.OptionalLong;

record GeorgeQuote(OptionalLong george, OptionalLong ahNet, String best, long gain, boolean levelled,
                   Extras extras) {
    record Extras(OptionalDouble held, OptionalDouble skin) {
    }

    static GeorgeQuote quote(OptionalLong george, OptionalDouble lowest, OptionalDouble median, double exp,
                             Extras extras, long margin, double claim) {
        double basis = Math.min(price(lowest), price(median));
        OptionalLong net = OptionalLong.empty();
        if (Double.isFinite(basis)) {
            // ListingQuote undercuts by one. Offset that to charge fees at the chosen BIN itself.
            var listing = ListingQuote.quote(OptionalDouble.of(Math.round(basis) + 1.0), OptionalDouble.empty(),
                    OptionalDouble.empty(), 1, true, false, "exact", 0, claim);
            if (listing.net() > 0) net = OptionalLong.of(listing.net());
        }
        if (george.orElse(0) <= 0) george = OptionalLong.empty();
        if (net.isEmpty() || george.isEmpty()) return new GeorgeQuote(george, net, "unknown", 0, exp > 0, extras);
        long g = george.getAsLong();
        long a = net.getAsLong();
        long gain = Math.abs(g - a);
        String best = gain == 0 || gain * 100.0 < Math.min(g, a) * (double) margin
                ? "close" : g > a ? "george" : "auction";
        return new GeorgeQuote(george, net, best, gain, exp > 0, extras);
    }

    private static double price(OptionalDouble amount) {
        return amount.orElse(0) > 0 ? amount.getAsDouble() : Double.POSITIVE_INFINITY;
    }
}
