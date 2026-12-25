package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

final class RodKind {
    enum Kind { ROD, LAVA_ROD, WEAPON, DIRT, SKIP, TOOL, NONE }

    // Ids from Hypixel's item list, whose lore names each a Lava Rod. TOPAZ_ROD alone is a guess from its name.
    private static final Set<String> LAVA_RODS = Set.of("STARTER_LAVA_ROD", "MAGMA_ROD", "INFERNO_ROD",
            "HELLFIRE_ROD", "POLISHED_TOPAZ_ROD", "TOPAZ_ROD", "BINGO_LAVA_ROD", "ELLES_LAVA_ROD");

    private RodKind() {}

    static Kind of(Optional<SkyblockItem> held, Function<TextPattern, Pattern> compiled) {
        if (held.isEmpty()) return Kind.NONE;
        var item = held.get();
        // As in Feesh, broken rods and Carnival tools aren't usable for normal fishing.
        if (compiled.apply(ReadyPatterns.CARNIVAL).matcher(item.name()).matches()) return Kind.SKIP;
        // Everything held is asked: only a rod says that it is broken, so other lore stays unread.
        if (!BaitReadings.rod(item)) return Kind.TOOL;
        if (item.lore().stream().anyMatch(compiled.apply(ReadyPatterns.BROKEN).asMatchPredicate())) return Kind.SKIP;
        if (item.id().equals("DIRT_ROD")) return Kind.DIRT;
        var type = compiled.apply(BaitReadings.ROD).matcher(item.type());
        if (type.matches() && type.group().contains("WEAPON")) return Kind.WEAPON;
        return LAVA_RODS.contains(item.id()) ? Kind.LAVA_ROD : Kind.ROD;
    }
}
