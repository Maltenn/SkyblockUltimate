package io.github.maltenn.skyblockultimate.api.estimate;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * What applying a reforge stone costs, by the reforge id item data carries, which is not always the
 * shown name: an End Stone Geode writes {@code warped} for Hyper, a Warped Stone {@code aote_stone}.
 * From NotEnoughUpdates-REPO (tools/recipes/build_reforge_fees.py).
 */
@Experimental
public record ReforgeFees(Map<String, Fee> byModifier, Map<String, Fee> byName, int skipped) {
    public static Rarity tier(Rarity rarity) {
        return rarity == Rarity.SPECIAL || rarity == Rarity.VERY_SPECIAL ? Rarity.MYTHIC : rarity;
    }

    private static final class Holder {
        static final ReforgeFees TABLE = parse(UpgradeTable.resource("reforge_fees.tsv"));
    }

    /** @param coins the fee for each item rarity */
    @Experimental
    public record Fee(String reforge, String stoneId, String stone, Map<Rarity, Long> coins) {
        public OptionalLong of(Rarity rarity) {
            Long fee = coins.get(tier(rarity));
            return fee == null ? OptionalLong.empty() : OptionalLong.of(fee);
        }
    }

    public static ReforgeFees load() {
        return Holder.TABLE;
    }

    public Optional<Fee> modifier(String modifier) {
        return Optional.ofNullable(byModifier.get(modifier.toLowerCase(Locale.ROOT)));
    }

    public Optional<Fee> reforge(String name) {
        return Optional.ofNullable(byName.get(name.toLowerCase(Locale.ROOT)));
    }

    public static ReforgeFees parse(List<String> lines) {
        Map<String, Fee> modifiers = new HashMap<>();
        Map<String, Fee> names = new HashMap<>();
        int skipped = 0;
        for (String line : lines) {
            String[] c = line.split("\t", -1);
            try {
                if (c.length != 5 || c[0].isBlank() || c[1].isBlank() || c[2].isBlank()) {
                    skipped++;
                    continue;
                }
                Fee fee = new Fee(c[1], c[2], c[3], Map.copyOf(coins(c[4])));
                for (String modifier : c[0].split("\\|")) modifiers.put(modifier, fee);
                names.put(c[1].toLowerCase(Locale.ROOT), fee);
            } catch (IllegalArgumentException invalid) {
                skipped++;
            }
        }
        return new ReforgeFees(Map.copyOf(modifiers), Map.copyOf(names), skipped);
    }

    private static Map<Rarity, Long> coins(String text) {
        Map<Rarity, Long> coins = new EnumMap<>(Rarity.class);
        if (!text.contains("=")) {
            long flat = Long.parseLong(text);
            for (Rarity rarity : Rarity.values()) coins.put(rarity, flat);
            return coins;
        }
        for (String entry : text.split(",")) {
            String[] pair = entry.split("=", 2);
            coins.put(Rarity.valueOf(pair[0]), Long.valueOf(pair[1]));
        }
        return coins;
    }
}
