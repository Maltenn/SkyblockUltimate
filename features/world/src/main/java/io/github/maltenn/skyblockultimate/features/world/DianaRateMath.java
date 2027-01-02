package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import static io.github.maltenn.skyblockultimate.features.world.DianaRateTable.TABLE;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.skyblock.DropOdds;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/** Probabilities are fractions until publication or display. */
record DianaRateMath(Map<RareKind, Double> rares, Map<DianaMagicReward, Double> kills) {
    static DianaRateMath calculate(Rarity griffin, double tracking, double magicFind) {
        var weights = new EnumMap<RareKind, Double>(RareKind.class);
        double total = 0;
        for (var creature : TABLE.creatures()) {
            if (!creature.unlocked(griffin)) continue;
            double weight = creature.weight() * (creature.elusive() ? 1 + tracking / 100 : 1);
            total += weight;
            if (creature.elusive()) weights.put(RareKind.of(creature.name()).orElseThrow(), weight);
        }
        double denominator = total;
        weights.replaceAll((kind, weight) -> weight / denominator);

        var kills = new LinkedHashMap<DianaMagicReward, Double>();
        for (var drop : TABLE.drops()) {
            Double base = drop.base().get(griffin);
            if (base != null && drop.creature().unlocked(griffin))
                kills.put(drop.reward(), DropOdds.chance(base / 100, magicFind));
        }
        return new DianaRateMath(Collections.unmodifiableMap(weights), Collections.unmodifiableMap(kills));
    }

    static double share(double kill) {
        return kill / 5;
    }

    static OptionalDouble dry(double chance, long since) {
        return since > 1 / chance ? OptionalDouble.of(DropOdds.none(chance, since)) : OptionalDouble.empty();
    }

    static String percent(double p) {
        return BigDecimal.valueOf(100 * p).setScale(p < 0.1 ? 2 : 1, RoundingMode.HALF_UP) + "%";
    }

    static String oneIn(double p) {
        return "1 in " + ShortNumber.grouped(Math.round(1 / p));
    }

    static String odds(double p) {
        return percent(p) + " · " + oneIn(p);
    }
}
