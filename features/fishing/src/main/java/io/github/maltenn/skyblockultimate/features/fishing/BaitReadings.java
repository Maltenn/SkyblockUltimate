package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;

final class BaitReadings {
    private static final Set<String> EXCLUDED = Set.of("PEST_BAIT", "PEST_TRAP_BAIT", "GARDEN_BAIT",
            "MOUSE_BAIT", "RAT_BAIT");
    /** Source: no reference (Feesh BaitUtils.kt and SkyHanni FishingApi.kt read the bait preview in
     * hotbar slot 9 instead, which selected() falls back to); UNVERIFIED */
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

    /** Source: no reference for the Fishing Festival line itself; shape follows the SkyHanni
     * 9.8.0 ScoreboardPattern.kt event countdowns ("Spooky Festival 50:54"), and the "Bonus" name comes
     * from SkyHanni CalendarApi.kt ("All day: Bonus Fishing Festival (40h)"); UNVERIFIED */
    static final TextPattern FESTIVAL = TextPattern.of("sidebar.fishing.festival",
            "(?:Event: )?(?:Bonus )?Fishing Festival(?: .*)?", "Fishing Festival", "Event: Fishing Festival 12m",
            "Fishing Festival 50:54", "Bonus Fishing Festival 39:12", "Event: Fishing Festival");

    /** Source: SkyHanni 9.8.0 ScoreboardPattern.kt tablist-no-color eventtime (WRAPPED-REGEX-TEST " Ends In: 27h"),
     * read under the tab EVENT widget as ScoreboardEventActiveTablist.kt does; OBSERVED. Live recording
     * 2026-12-14 shows the widget as "Event: Fishing Festival" with " Starts In: 4h" when it is only
     * upcoming, so only an "Ends In" line means the festival is on. */
    static final TextPattern EVENT_ENDS = TextPattern.of("tab.fishing.event_ends",
            "\\s*Ends In: (?<time>.+)", "Ends In: 27h", " Ends In: 27h", "Ends In: 59m");

    /** Source: SBO PartyEventHints.kt; OBSERVED */
    static final TextPattern ROD = TextPattern.anchored("item.fishing.rod_type", "FISHING ",
            ".*FISHING (?:ROD|WEAPON).*", "FISHING ROD", "LEGENDARY FISHING WEAPON");

    private BaitReadings() {}

    /** One per feature, used synchronously on the client thread. */
    static final class Storage {
        private Matcher title = STORAGE.compiled().matcher("");

        enum Kind { BAG, SACK, OTHER }

        Kind classify(Menu menu) {
            var pattern = STORAGE.compiled();
            if (title.pattern() != pattern) title = pattern.matcher("");
            if (!title.reset(menu.title()).matches()) return Kind.OTHER;
            return title.start("bag") >= 0 ? Kind.BAG : Kind.SACK;
        }
    }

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
        return item != null && (item.id().endsWith("_ROD") || item.id().startsWith("ROD_OF_") || rodType(item.type()));
    }

    /** Every item is asked, so the expression starts only on its literal. A corrected one may have lost that. */
    private static boolean rodType(String type) {
        var expression = ROD.compiled();
        if (!type.contains(ROD.anchor().orElseThrow()) && expression.pattern().equals(ROD.regex())) return false;
        return expression.matcher(type).matches();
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
                String id = id(name);
                if (bait(id)) return id;
            }
        }
        for (int i = -1; i < 8; i++) {
            var item = slots.get(i == -1 ? 8 : i);
            if (item != null && bait(item)) return item.id();
        }
        return "";
    }

    // Hypixel renamed three baits; their ids kept the old names. Source: Feesh BaitUtils.kt; OBSERVED.
    private static final Map<String, String> RENAMED = Map.of(
            "MINNOW_BAIT", "Basic Bait", "DARK_BAIT", "Epic Bait", "LIGHT_BAIT", "Legendary Bait");

    /** The bait id for a live item name, such as Epic Bait or Obfuscated-1 SILVER (Feesh BaitUtils.kt). */
    static String id(String name) {
        String clean = name.strip();
        for (var entry : RENAMED.entrySet()) {
            if (entry.getValue().equalsIgnoreCase(clean)) return entry.getKey();
        }
        if (clean.regionMatches(true, 0, "Obfuscated-", 0, 11)) clean = "OBFUSCATED_FISH_" + clean.substring(11);
        return clean.toUpperCase(Locale.ROOT).replaceAll("\\s+", "_");
    }

    static String name(String id) {
        if (id.isEmpty()) return "No Bait";
        if (RENAMED.containsKey(id)) return RENAMED.get(id);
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

    static void read(Menu menu, Storage storage, Map<String, Long> bag, Map<String, Long> sack) {
        if (menu.items().isEmpty()) return;
        var kind = storage.classify(menu);
        if (kind == Storage.Kind.OTHER) return;
        boolean isBag = kind == Storage.Kind.BAG;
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
