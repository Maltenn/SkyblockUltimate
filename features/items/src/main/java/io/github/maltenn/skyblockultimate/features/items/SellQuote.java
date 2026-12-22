package io.github.maltenn.skyblockultimate.features.items;

import java.util.Optional;
import java.util.OptionalDouble;

/** Net proceeds for a stack. Tax is a fraction, minimum gain is a whole percent. */
record SellQuote(OptionalDouble instant, OptionalDouble offer, OptionalDouble npc,
                 String best, double total, String second, double gain) {
    static final String INSTANT = "insta_sell";
    static final String OFFER = "sell_order";
    static final String NPC = "npc";

    static Optional<SellQuote> quote(OptionalDouble buy, OptionalDouble sell, OptionalDouble npcPrice,
                                     long count, double tax, long minGainPercent) {
        int known = (buy.isPresent() ? 1 : 0) + (sell.isPresent() ? 1 : 0) + (npcPrice.isPresent() ? 1 : 0);
        if (known < 2) {
            return Optional.empty();
        }
        OptionalDouble instant = proceeds(sell, count, tax);
        OptionalDouble offer = proceeds(buy, count, tax);
        OptionalDouble npc = proceeds(npcPrice, count, 0);
        double now = instant.orElse(Double.NEGATIVE_INFINITY);
        if (offer.isPresent() && offer.getAsDouble() < now) {
            offer = instant;
        }
        double listing = offer.orElse(Double.NEGATIVE_INFINITY);
        double vendor = npc.orElse(Double.NEGATIVE_INFINITY);
        boolean worthListing = listing > now && (sell.isEmpty()
                || buy.getAsDouble() * 100 >= sell.getAsDouble() * (100 + minGainPercent));
        String best;
        String second;
        double total;
        double runnerUp;
        if (vendor > now && (vendor >= listing || !worthListing)) {
            best = NPC;
            total = vendor;
            second = listing > now ? OFFER : INSTANT;
            runnerUp = Math.max(now, listing);
        } else if (worthListing) {
            best = OFFER;
            total = listing;
            second = vendor > now ? NPC : INSTANT;
            runnerUp = Math.max(now, vendor);
        } else {
            best = INSTANT;
            total = now;
            second = listing >= vendor ? OFFER : NPC;
            runnerUp = Math.max(listing, vendor);
        }
        // A faster sale chosen below the threshold earns no premium over the skipped offer.
        return Optional.of(new SellQuote(instant, offer, npc, best, total, second, Math.max(0, total - runnerUp)));
    }

    private static OptionalDouble proceeds(OptionalDouble unit, long count, double tax) {
        return unit.isPresent() ? OptionalDouble.of(unit.getAsDouble() * (1 - tax) * count) : OptionalDouble.empty();
    }
}
