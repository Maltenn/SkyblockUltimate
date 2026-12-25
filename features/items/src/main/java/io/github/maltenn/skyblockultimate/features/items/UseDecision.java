package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.ItemLocks;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

final class UseDecision {
    private UseDecision() {}

    /** Eaten early, one of these loses the hours it was carried. Source: Skyblocker Constants.java (EVOLVING_CONSUMABLES); OBSERVED */
    private static final Set<String> EVOLVING = Set.of("NEW_BOTTLE_OF_JYRRE", "DARK_CACAO_TRUFFLE", "DISCRITE",
            "MOBY_DUCK", "ROSEWATER_FLASK", "NOT_VERY_MOLDY_BREAD");

    record Limits(long minValue, boolean unknown, String minRarity, boolean evolving) {
        Limits(long minValue, boolean unknown, String minRarity) { this(minValue, unknown, minRarity, true); }
    }

    static boolean evolving(SkyblockItem item) { return EVOLVING.contains(item.id()); }

    static boolean listed(SkyblockItem item, Set<String> entries) {
        return !entries.isEmpty() && (entries.contains(item.id().toLowerCase(Locale.ROOT))
                || entries.contains(item.name().toLowerCase(Locale.ROOT)));
    }

    static Optional<String> reason(SkyblockItem item, double value, Limits limits, Set<String> locks,
                                   Set<String> allow, Set<String> protect) {
        if (listed(item, allow)) {
            return Optional.empty();
        }
        boolean protectedByList = listed(item, protect);
        boolean evolving = evolving(item);
        if (!protectedByList && !evolving && !ConsumeHints.consumable(item)) {
            return Optional.empty();
        }
        if (locks.contains(ItemLocks.key(item))) {
            return Optional.of("locked");
        }
        if (evolving && limits.evolving()) {
            return Optional.of("still growing");
        }
        if (value >= 0) {
            return protectedByList || value >= limits.minValue()
                    ? Optional.of("worth about " + Format.coins(value) + " coins") : Optional.empty();
        }
        if (protectedByList || limits.unknown() && meetsRarity(item, limits.minRarity())) {
            return Optional.of("price unknown");
        }
        return Optional.empty();
    }

    private static boolean meetsRarity(SkyblockItem item, String minimum) {
        return item.rarity().isEmpty() || minimum.equals("off")
                || item.rarity().get().compareTo(Rarity.parse(minimum).orElseThrow()) >= 0;
    }
}
