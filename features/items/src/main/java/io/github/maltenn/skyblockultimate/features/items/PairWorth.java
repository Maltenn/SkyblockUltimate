package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.features.items.RewardPricer.PriceMode;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** What the reward of a card is worth, so the clicks left go to the best pairs. */
final class PairWorth {
    /** @param coins 0 without a price */
    record Worth(long coins, long xp) {
        String text() {
            if (coins > 0) return Format.coins(coins);
            return xp > 0 ? Format.shortNumber(xp) + " XP" : "";
        }
    }

    static final PairWorth NONE = new PairWorth(null);
    private static final Worth UNKNOWN = new Worth(0, 0);
    private final RewardPricer pricer;

    PairWorth(Prices prices) {
        pricer = prices == null ? null : new RewardPricer(prices);
    }

    Worth of(Card card) {
        if (card.powerup()) return UNKNOWN;
        var reward = RewardLine.parse(card.label(), Optional.empty());
        if (reward instanceof RewardLine.Xp xp) return new Worth(0, xp.amount());
        if (pricer == null) return UNKNOWN;
        var reading = new RewardScreen.Reading(ExperimentTask.SUPERPAIRS, SuperpairsTier.UNKNOWN, List.of(reward));
        return new Worth(pricer.quote(reading, PriceMode.SELL, Map.of()).loot(), 0);
    }

    /** Known pairs, the dearest first; experience comes after coins, and what nobody prices stays last. */
    List<Card> ranked(PairBoard board) {
        return board.pairs().stream().sorted(Comparator.comparingLong((Card c) -> of(c).coins())
                .thenComparingLong(c -> of(c).xp()).reversed()).toList();
    }

    static int affordable(PairBoard board) {
        long clicks = board.clicksLeft().orElse(Long.MAX_VALUE);
        return (int) Math.min(board.knownPairs(), clicks / 2);
    }

    /** Slots of pairs the clicks left do not reach, once the better ones are taken. */
    Set<Integer> beyond(PairBoard board) {
        int affordable = affordable(board);
        // With no pair in reach there is nothing to choose, so all of them keep their mark.
        if (affordable == 0 || affordable >= board.knownPairs()) return Set.of();
        var slots = new HashSet<Integer>();
        ranked(board).stream().skip(affordable).forEach(card -> {
            slots.add(card.slot());
            board.partner(card.slot()).ifPresent(slots::add);
        });
        return slots;
    }
}
