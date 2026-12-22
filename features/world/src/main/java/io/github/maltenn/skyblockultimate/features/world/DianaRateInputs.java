package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import java.util.Locale;
import java.util.Optional;

record DianaRateInputs(double tracking, String source, long at, double burrow, double mf, String mfSource,
                       Rarity griffin, String griffinSource) {
    record Reading(double value, long at, String source) {
        static final Reading UNKNOWN = new Reading(0, 0, "not read");

        Reading update(double next, long time, String from) {
            return time < at || (value == next && !equals(UNKNOWN)) ? this : new Reading(next, time, from);
        }
    }

    static Optional<Rarity> rarity(String word) {
        return Optional.ofNullable(word).flatMap(Rarity::parse).filter(r -> r.compareTo(Rarity.MYTHIC) <= 0);
    }

    static Optional<Rarity> active(String direct, String name, String rank) {
        return rarity(direct).or(() -> RarePatterns.GRIFFIN.compiled().matcher(name).matches()
                ? rarity(rank) : Optional.empty());
    }

    static DianaRateInputs choose(Reading stat, Reading general, Long last, Rarity active, Rarity saved,
                                  double tracking, double burrow, double mf, String griffin) {
        var base = tracking >= 0 ? new Reading(tracking, 0, "set") : stat;
        var find = mf >= 0 ? new Reading(mf, 0, "set")
                : last != null ? new Reading(last, 0, "last drop")
                : general.equals(Reading.UNKNOWN) ? general : new Reading(general.value, general.at, "menu, general");
        var override = griffin.equals("auto") ? null : rarity(griffin).orElse(null);
        Rarity tier = override != null ? override : active != null ? active : saved != null ? saved : Rarity.LEGENDARY;
        String from = override != null ? "set" : active != null ? "" : saved != null ? "saved" : "assumed";
        return new DianaRateInputs(base.value + burrow, base.source, base.at, burrow, find.value, find.source,
                tier, from);
    }

    String word() {
        return griffin.name().toLowerCase(Locale.ROOT);
    }
}
