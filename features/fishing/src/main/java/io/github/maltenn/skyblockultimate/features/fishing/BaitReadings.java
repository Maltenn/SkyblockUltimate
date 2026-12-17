package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class BaitReadings {
    private static final Set<String> EXCLUDED = Set.of("PEST_BAIT", "PEST_TRAP_BAIT", "GARDEN_BAIT",
            "MOUSE_BAIT", "RAT_BAIT");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern SELECTED = TextPattern.of("item.fishing.selected_bait",
            "(?i)(?:(?:Selected|Active) )?Bait: (?<name>[a-z0-9' -]+ Bait|None|No Bait)",
            "Selected Bait: Fish Bait", "Bait: None");
    /** Source: SkyHanni FishingApi.kt; OBSERVED */
    static final TextPattern REMAINING = TextPattern.of("item.fishing.bait_remaining",
            "Bait Remaining: (?<n>[0-9,]{1,13})", "Bait Remaining: 49", "Bait Remaining: 1,024");
    /** Source: SkyHanni SackApi.kt, OldSkyblockMenu.kt; OBSERVED */
    static final TextPattern STORAGE = TextPattern.of("menu.fishing.bait_storage",
            "(?i)(?<bag>(?:Bait|Fishing) Bag)|(?:[a-z]+ )*Sacks?",
            "Bait Bag", "Fishing Bag", "Fishing Sack", "Enchanted Agronomy Sack", "Large Fishing Sack", "Bait Sack");

    /** Source: SkyHanni SackApi.kt; OBSERVED */
    static final TextPattern STORED = TextPattern.of("menu.fishing.bait_stored",
            "(?:(?:Stored|Amount|Bait Remaining|I{1,3}): *|(?=[^/]+/))(?<n>" + FishingCounts.NUMBER + ")(?: */ *" + FishingCounts.NUMBER + ")?",
            "Stored: 28,183/60.5k", "Stored: 0/60.5k", "Stored: 200/20,160", "Amount: 45");

    /** Source: no reference; UNVERIFIED */
    static final TextPattern FESTIVAL = TextPattern.of("sidebar.fishing.festival",
            "(?:Event: )?Fishing Festival(?: .*)?", "Fishing Festival", "Event: Fishing Festival 12m");

    /** Source: SBO PartyEventHints.kt; OBSERVED */
    static final TextPattern ROD = TextPattern.of("item.fishing.rod_type",
            ".*FISHING (?:ROD|WEAPON).*", "FISHING ROD", "LEGENDARY FISHING WEAPON");

    private BaitReadings() {}

    /** Source: SkyHanni FishingApi.kt; OBSERVED */
    private static final Set<String> TROPHY_BAIT = Set.of(
            "OBFUSCATED_FISH_1_BRONZE", "OBFUSCATED_FISH_1_SILVER", "OBFUSCATED_FISH_1_GOLD", "OBFUSCATED_FISH_1_DIAMOND",
            "OBFUSCATED_FISH_2_BRONZE", "OBFUSCATED_FISH_2_SILVER", "OBFUSCATED_FISH_2_GOLD", "OBFUSCATED_FISH_2_DIAMOND");

    static boolean bait(String id) {
        return TROPHY_BAIT.contains(id) || id.endsWith("_BAIT") && !EXCLUDED.contains(id);
    }

    static boolean bait(SkyblockItem item) {
        return bait(item.id()) || ("BAIT".equals(item.type()) && !EXCLUDED.contains(item.id()));
    }

    static boolean rod(SkyblockItem item) {
        return item != null && (ROD.compiled().matcher(item.type()).matches()
                || item.id().endsWith("_ROD") || item.id().startsWith("ROD_OF_"));
    }

    static String selected(SkyblockItem rod, Map<Integer, SkyblockItem> slots) {
        if (rod(rod)) {
            for (String line : rod.lore()) {
                var match = SELECTED.compiled().matcher(line.strip());
                if (!match.matches()) continue;
                String name = match.group("name");
                if (name.equalsIgnoreCase("None") || name.equalsIgnoreCase("No Bait")) return "";
                for (var item : slots.values()) {
                    if (bait(item) && item.name().equalsIgnoreCase(name)) return item.id();
                }
                String id = name.toUpperCase(Locale.ROOT).replace(' ', '_');
                if (bait(id)) return id;
            }
        }
        for (int i = -1; i < 8; i++) {
            var item = slots.get(i == -1 ? 8 : i);
            if (item != null && bait(item)) return item.id();
        }
        return "";
    }

    static String name(String id) {
        if (id.isEmpty()) return "No Bait";
        StringBuilder name = new StringBuilder();
        for (String word : id.toLowerCase(Locale.ROOT).split("_")) {
            if (!word.isEmpty()) name.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1)).append(' ');
        }
        return name.toString().strip();
    }

    static long number(TextPattern pattern, List<String> lines) {
        for (String line : lines) {
            var match = pattern.compiled().matcher(line.strip());
            if (match.matches()) {
                long parsed = FishingCounts.parse(match.group("n"));
                if (parsed >= 0) return parsed;
            }
        }
        return -1;
    }

    static long remaining(SkyblockItem item) {
        return number(REMAINING, item.lore());
    }

    static void read(Menu menu, Map<String, Long> bag, Map<String, Long> sack) {
        var title = STORAGE.compiled().matcher(menu.title());
        if (!title.matches() || menu.items().isEmpty()) return;
        boolean isBag = title.group("bag") != null;
        Map<String, Long> counts = new HashMap<>();
        for (var item : menu.items()) {
            String id = item.skyblockId().orElse("");
            if (!bait(id)) continue;
            long stored = number(STORED, item.lore());
            if (isBag || stored >= 0) counts.merge(id, stored < 0 ? item.count() : stored, Long::sum);
        }
        if (isBag) bag.clear();
        (isBag ? bag : sack).putAll(counts);
    }
}
