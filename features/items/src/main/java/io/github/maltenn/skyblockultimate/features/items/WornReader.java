package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntFunction;

final class WornReader {
    /** Necklace, cloak, belt and gloves (2026-12-14-menus.jsonl.gz, tick 12363; VERIFIED). */
    private static final Set<Integer> WORN_IN_LOADOUTS = Set.of(10, 19, 28, 37);

    Optional<WornReading> read(Menu menu) {
        return read(menu, slot -> List.of());
    }

    /** @param tooltip the name and lore of a slot as the game wrote them */
    Optional<WornReading> read(Menu menu, IntFunction<List<String>> tooltip) {
        if (menu.items().isEmpty()) return Optional.empty();
        boolean equipment = menu.type().equals("equipment_and_stats");
        boolean sets = equipment && ItemPatterns.EQUIPMENT_SETS.compiled().matcher(menu.title()).matches();
        // The left of the Loadouts menu shows what is worn now, whatever loadout it came from.
        boolean loadouts = menu.type().equals("loadouts");
        int selector = -1;
        if (sets) {
            for (var item : menu.items()) {
                var match = LoadoutPatterns.SELECTOR.compiled().matcher(item.name().strip());
                // "Slot N: Equipped" (SkyHanni, Odin); the lime dye marks the worn set as in SkyHanni and Skyblocker.
                if (match.matches() && (match.group("state").strip().equals("Equipped")
                        || item.itemId().equals("minecraft:lime_dye"))) {
                    if (selector >= 0) return Optional.empty();
                    selector = item.slot();
                }
            }
            if (selector < 0) return Optional.empty();
        } else if (!equipment && !loadouts && !EquipmentPatterns.STATS_TITLE.compiled().matcher(menu.title()).matches()) {
            return Optional.empty();
        }

        var slots = new EnumMap<WornKind, WornSlot>(WornKind.class);
        var ambiguous = EnumSet.noneOf(WornKind.class);
        boolean complete = sets;
        for (MenuItem item : menu.items()) {
            if (item.slot() >= menu.slots() - 9) complete = true;
            if (item.skyblockId().isEmpty()) continue;
            if (loadouts && !WORN_IN_LOADOUTS.contains(item.slot())) continue;
            if (sets) {
                int distance = selector - item.slot();
                if (distance < 9 || distance > 36 || distance % 9 != 0 || item.itemId().endsWith("_pane")) continue;
            }
            for (String line : item.lore().reversed()) {
                var type = WornKind.typeLine(line);
                if (type.isEmpty()) continue;
                String word = type.get();
                WornKind kind = WornKind.ofType(word).orElseThrow();
                var piece = WornSlot.worn(item.skyblockId().get(), item.name(), word)
                        .withTip(tooltip.apply(item.slot()));
                if (slots.put(kind, piece) != null) ambiguous.add(kind);
                break;
            }
        }
        if (complete) {
            for (var kind : WornKind.values()) slots.putIfAbsent(kind, WornSlot.EMPTY);
        }
        ambiguous.forEach(slots::remove);
        return slots.isEmpty() ? Optional.empty() : Optional.of(new WornReading(sets ? "equipment_sets" : loadouts ? "loadouts" : "menu", slots));
    }
}
