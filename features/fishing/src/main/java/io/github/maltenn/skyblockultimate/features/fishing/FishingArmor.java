package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.StringJoiner;
import java.util.function.Function;
import java.util.regex.Pattern;

final class FishingArmor {
    record Reading(int fishing, int unknown, int worn, String fingerprint) {}

    // Lore first. Names from docs/game cover the moments when lore hasn't arrived yet.
    private static final Set<String> KNOWN = Set.of("ANGLER_", "SALMON_", "SPONGE_", "DIVER_", "SHARK_SCALE_",
            "SLUG_BOOTS", "MOOGMA_LEGGINGS", "FLAMING_CHESTPLATE", "TAURUS_HELMET", "THUNDER_", "MAGMA_LORD_",
            "BRONZE_HUNTER_", "SILVER_HUNTER_", "GOLD_HUNTER_", "DIAMOND_HUNTER_");

    private FishingArmor() {}

    static Reading count(List<Optional<SkyblockItem>> worn, Set<String> extraPrefixes,
                         Function<TextPattern, Pattern> compiled) {
        var stat = compiled.apply(ReadyPatterns.STAT).asMatchPredicate();
        var ids = new StringJoiner(",");
        int fishing = 0;
        int unknown = 0;
        int pieces = 0;
        for (var slot : worn) {
            ids.add(slot.map(SkyblockItem::id).orElse(""));
            if (slot.isEmpty()) continue;
            pieces++;
            var item = slot.get();
            if (item.lore().stream().anyMatch(stat) || KNOWN.stream().anyMatch(item.id()::startsWith)
                    || extraPrefixes.stream().anyMatch(item.id()::startsWith)) fishing++;
            else if (item.lore().isEmpty()) unknown++;
        }
        return new Reading(fishing, unknown, pieces, ids.toString());
    }
}
