package io.github.maltenn.skyblockultimate.features.garden;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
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

    private static OptionalDouble positive(OptionalDouble amount) {
        return amount.orElse(0) > 0 && Double.isFinite(amount.getAsDouble()) ? amount : OptionalDouble.empty();
    }
}
