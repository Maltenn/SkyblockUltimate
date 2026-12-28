package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaRateTable.TABLE;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/** Probabilities are fractions until publication or display. */
record DianaRateMath(Map<RareKind, Double> rares, Map<DianaMagicReward, Double> kills) {
    /** More does nothing since patch 0.27.3, before that it was 900. Source: docs/game/guides/diana.md. */
    static final double MAGIC_FIND_CAP = 500;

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
                kills.put(drop.reward(), Math.min(1, base / 100 * (1 + Math.min(MAGIC_FIND_CAP, magicFind) / 100)));
        }
        return new DianaRateMath(Collections.unmodifiableMap(weights), Collections.unmodifiableMap(kills));
    }

    static double share(double kill) {
        return kill / 5;
    }

    static OptionalDouble dry(double chance, long since) {
        return since > 1 / chance ? OptionalDouble.of(Math.pow(1 - chance, since)) : OptionalDouble.empty();
    }

    static String percent(double p) {
        return BigDecimal.valueOf(100 * p).setScale(p < 0.1 ? 2 : 1, RoundingMode.HALF_UP) + "%";
    }

    static String odds(double p) {
        return percent(p) + " · 1 in " + Math.round(1 / p);
    }
}
