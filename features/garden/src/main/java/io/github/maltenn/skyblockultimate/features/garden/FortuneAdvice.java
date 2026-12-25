package io.github.maltenn.skyblockultimate.features.garden;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

final class FortuneAdvice {
    private FortuneAdvice() {}

    record Candidate(String label, double gain, OptionalDouble coins, String cost) {
        double per() { return coins.orElse(Double.POSITIVE_INFINITY) / gain; }
        String step() { return label + " +" + FortuneCards.number(gain); }
    }

    static List<Candidate> rank(double plotGain, long compost, OptionalDouble plotCoins,
                                FortuneSnapshot.Anita offer, OptionalDouble ticketPrice) {
        var options = new ArrayList<Candidate>(2);
        if (plotGain > 0 && (compost > 0 || plotCoins.orElse(0) > 0)) {
            options.add(new Candidate("Plot", plotGain, positive(plotCoins),
                    compost > 0 ? "Compost ×" + compost : ""));
        }
        if (offer != null && offer.tickets() > 0 && offer.gain() > 0) {
            var coins = positive(ticketPrice).isPresent()
                    ? OptionalDouble.of(ticketPrice.getAsDouble() * offer.tickets()) : OptionalDouble.empty();
            String medals = offer.medals().isEmpty() ? "" : offer.medals() + ", ";
            options.add(new Candidate("Anita", offer.gain(), coins, medals + offer.tickets() + " tickets"));
        }
        options.sort(Comparator.comparingDouble(Candidate::per));
        return List.copyOf(options);
    }

    /** Brass of each Crop Upgrade tier and the Garden level it needs. Source: NotEnoughUpdates-REPO garden.json (MIT), levels from the wiki. */
    private static final long[] BRASS = {5, 10, 20, 50, 100, 500, 1000, 2000, 4000};
    private static final int[] LEVELS = {2, 4, 6, 8, 10, 12, 13, 14, 15};
    static final int SHOWN = 4;

    /**
     * The next Crop Upgrade at the Desk.
     *
     * @param brassValue coins one Brass is worth at SkyMart, @param level the Garden level, 0 when unknown
     */
    static Optional<Candidate> crop(String crop, FortuneSnapshot.Upgrade now, OptionalDouble brassValue, long level) {
        // Another number of tiers than the table's: the game changed, so its prices are unknown too.
        if (now == null || now.max() != BRASS.length || now.tier() >= now.max()) return Optional.empty();
        if (level > 0 && level < LEVELS[now.tier()]) return Optional.empty();
        double gain = now.tier() == 0 ? 5 : now.fortune() / now.tier();
        if (!(gain > 0)) return Optional.empty();
        long brass = BRASS[now.tier()];
        var rate = positive(brassValue);
        return Optional.of(new Candidate(crop + " tier " + (now.tier() + 1), gain,
                rate.isPresent() ? OptionalDouble.of(rate.getAsDouble() * brass) : rate, brass + " Brass"));
    }

    /** The best of all lists. */
    static List<Candidate> best(List<Candidate> options) {
        return options.stream().sorted(Comparator.comparingDouble(Candidate::per)).limit(SHOWN).toList();
    }

    private static OptionalDouble positive(OptionalDouble amount) {
        return amount.orElse(0) > 0 && Double.isFinite(amount.getAsDouble()) ? amount : OptionalDouble.empty();
    }
}
