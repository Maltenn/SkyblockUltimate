package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.Optional;
import java.util.OptionalDouble;

/** IDs from SBO ItemLookup.kt. SkyHanni SkyBlockItemModifierUtils.kt identifies the collected_coins field. */
record DianaCrownReading(String uuid, long coins, OptionalDouble magicFind, Source source) {
    enum Source { ATTRIBUTE, LORE }

    static boolean crown(SkyblockItem item) {
        return item.id().equals("CROWN_OF_AVARICE") || item.id().equals("CROWN_OF_AVARICE_CELEBRATION");
    }

    static Optional<DianaCrownReading> read(SkyblockItem item) {
        if (!crown(item)) return Optional.empty();
        var attribute = item.number("collected_coins");
        long count = attribute.map(Number::longValue).orElse(-1L);
        boolean afterCoins = false;
        var bonus = OptionalDouble.empty();
        for (String line : item.lore()) {
            if (!afterCoins) {
                var match = DianaCrownPatterns.COINS.compiled().matcher(line);
                if (!match.matches()) continue;
                afterCoins = true;
                if (attribute.isEmpty()) {
                    try {
                        count = Long.parseLong(match.group("coins").replace(",", ""));
                    } catch (NumberFormatException overflow) {
                        return Optional.empty();
                    }
                }
            } else {
                var match = DianaCrownPatterns.MAGIC_FIND.compiled().matcher(line);
                if (!match.matches()) continue;
                double mf = Double.parseDouble(match.group("mf"));
                if (Double.isFinite(mf)) bonus = OptionalDouble.of(mf);
                break;
            }
        }
        if (count < 0) return Optional.empty();
        return Optional.of(new DianaCrownReading(item.uuid().orElse(""), Math.min(count, DianaCrownWatch.MAX),
                bonus, attribute.isPresent() ? Source.ATTRIBUTE : Source.LORE));
    }
}
