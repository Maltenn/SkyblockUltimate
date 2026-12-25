package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

final class MagicalPowerPatterns {
    private static final String PREFIX = "menu.magical_power.";
    private static final String NUMBER = "\\d{1,12}|\\d{1,3}(?:,\\d{3}){1,3}";
    /** Source: live recording, Accessory Bag in Your Bags, SkyHanni MaxwellApi.kt; VERIFIED. "Magical Power" is the name before patch 0.26.1 */
    private static final TextPattern TOTAL = TextPattern.of(PREFIX + "total",
            "(?:Magical|Accessory) Power: (?<mp>" + NUMBER + ")", "Accessory Power: 1,290", "Accessory Power: 419", "Magical Power: 1,263");
    /** Source: SkyHanni MaxwellApi.kt; OBSERVED */
    private static final TextPattern BREAKDOWN = TextPattern.of(PREFIX + "breakdown_total",
            "Total: (?<mp>" + NUMBER + "|\\d{1,3}(?:\\.\\d{3}){1,3}) (?:Magical|Accessory) Power",
            "Total: 419 Accessory Power", "Total: 1,263 Accessory Power",
            "Total: 1.263 Accessory Power", "Total: 419 Magical Power");
    /** Source: live recording, Accessory Bag in Your Bags, SkyHanni MaxwellApi.kt; VERIFIED */
    private static final TextPattern SELECTED = TextPattern.of(PREFIX + "selected",
            "Selected Power: (?<power>.+)", "Selected Power: Bloody", "Selected Power: Silky",
            "Selected Power: Sighted");
    /** Source: live recording 2026-12-14, Power Stone in the Loadouts menu; VERIFIED */
    private static final TextPattern CURRENT = TextPattern.anchored(PREFIX + "loadout_current", "Current: ",
            "Current: (?<power>.+)", "Current: Hurtful", "Current: Itchy");
    /** Source: SkyHanni MaxwellApi.kt; OBSERVED */
    private static final TextPattern LOCKED = TextPattern.of(PREFIX + "locked",
            "Requires .*Redstone Collection.*", "Requires Redstone Collection II", "Requires 250 Redstone Collection!",
            "Requires Redstone Collection II.");
    /**
     * Source: live recording, Stats Tuning in the Loadouts menu ("Your Tuning Points: 167"); VERIFIED there.
     * Where we read it, on Maxwell's own button, it is UNVERIFIED (no reference).
     */
    private static final TextPattern POINTS = TextPattern.of(PREFIX + "tuning_points",
            "(?:Your )?Tuning Points: (?<points>" + NUMBER + ")", "Your Tuning Points: 167", "Tuning Points: 126");
    /** Source: Skyblocker StatsTuningAdder.java; OBSERVED */
    private static final TextPattern FREE = TextPattern.of(PREFIX + "unassigned",
            "Unassigned Points: (?<free>" + NUMBER + ")!*", "Unassigned Points: 0", "Unassigned Points: 3!!",
            "Unassigned Points: 3!!!");
    /** Source: SkyHanni StatsTuning.kt; OBSERVED */
    private static final TextPattern STAT = TextPattern.of(PREFIX + "stat_points",
            "Stat has: (?<points>" + NUMBER + ") points?", "Stat has: 1 point", "Stat has: 34 points",
            "Stat has: 3 points");
    /** Source: SkyHanni MaxwellApi.kt; OBSERVED */
    private static final TextPattern MARKER = TextPattern.of(PREFIX + "power_selected",
            "Power is selected!\\s*", "Power is selected!", "Power is selected! ");
    /** Source: SkyHanni MaxwellApi.kt; OBSERVED */
    static final TextPattern PICK = TextPattern.anchored("chat.magical_power.selected", "You selected the ",
            "You selected the (?<power>.+?) (?:power )?for your Accessory Bag!",
            "You selected the Bloody power for your Accessory Bag!", "You selected the Silky for your Accessory Bag!",
            "You selected the Sighted power for your Accessory Bag!");
    /** Source: SkyHanni MaxwellApi.kt; OBSERVED */
    static final TextPattern SET = TextPattern.anchored("chat.magical_power.set", "Your selected power was set to ",
            "Your selected power was set to (?<power>.+)!", "Your selected power was set to Bloody!",
            "Your selected power was set to Silky!",
            "Your selected power was set to Sighted!");
    /** Source: SkyHanni MaxwellApi.kt; OBSERVED */
    static final TextPattern AUTO = TextPattern.anchored("chat.magical_power.auto_tuned", "Your Tuning Points",
            "Your Tuning Points were auto-assigned as convenience!\\s*",
            "Your Tuning Points were auto-assigned as convenience!", "Your Tuning Points were auto-assigned as convenience! ");
    /** Source: live recording 2026-12-14, SkyHanni MagicalPowerDisplay.kt (contacts); OBSERVED */
    static final TextPattern CONTACTS = TextPattern.anchored(PREFIX + "abiphone_contacts", "Your contacts",
            "Your contacts: (?<contacts>\\d{1,3})/\\d{1,3}", "Your contacts: 1/75", "Your contacts: 52/60", "Your contacts: 0/0");
    static final List<TextPattern> ALL = List.of(TOTAL, BREAKDOWN, SELECTED, CURRENT, LOCKED, POINTS, FREE, STAT,
            MARKER, PICK, SET, AUTO, CONTACTS);

    private MagicalPowerPatterns() {}

    record Reading(Long mp, String power, Long points, Long free, Map<String, Long> split, boolean locked) {}

    /** How many contacts the player's Abiphone lists, or null on any other menu. */
    static Long contacts(Menu menu) {
        if (!menu.type().equals("contacts")) return null;
        for (var item : menu.items()) {
            for (String line : item.lore()) {
                var match = CONTACTS.compiled().matcher(line.strip());
                if (match.matches()) return Long.valueOf(match.group("contacts"));
            }
        }
        return null;
    }

    static Reading read(Menu menu) {
        if (menu.items().isEmpty()) return null;
        return switch (menu.type()) {
            case "your_bags" -> {
                var lore = lore(menu, "Accessory Bag");
                Long mp = number(lore, TOTAL, "mp");
                boolean locked = mp == null && lore.stream().anyMatch(s -> LOCKED.compiled().matcher(s.strip()).matches());
                if (locked) yield new Reading(0L, null, null, null, null, true);
                yield new Reading(mp, find(lore, SELECTED, "power"), null, null, null, false);
            }
            case "thaumaturgy" -> {
                var tuning = lore(menu, "Stats Tuning");
                String power = null;
                for (var item : menu.items()) {
                    if (!item.lore().isEmpty() && MARKER.compiled().matcher(item.lore().getLast().strip()).matches()) {
                        power = item.name().strip();
                        break;
                    }
                }
                yield new Reading(number(menu.items().stream().flatMap(i -> i.lore().stream()).toList(),
                                BREAKDOWN, "mp"), power,
                        number(tuning, POINTS, "points"), number(tuning, FREE, "free"), null, false);
            }
            // Its Stats Tuning button counts more points than Accessory Power gives, so only the power is taken.
            case "loadouts" -> new Reading(null, find(lore(menu, "Power Stone"), CURRENT, "power"), null, null, null, false);
            case "stats_tuning" -> {
                Map<String, Long> split = new TreeMap<>();
                for (var item : menu.items()) {
                    Long points = number(item.lore(), STAT, "points");
                    if (points == null) continue;
                    String key = item.name().strip().toLowerCase(Locale.ROOT)
                            .replaceAll("^[^a-z]+|[^a-z]+$", "").replaceAll("[^a-z]+", "_");
                    if (!key.isEmpty()) split.put(key, points);
                }
                yield new Reading(null, null, null, number(lore(menu, "Stats Tuning"), FREE, "free"),
                        split.isEmpty() ? null : split, false);
            }
            default -> null;
        };
    }

    private static List<String> lore(Menu menu, String name) {
        return menu.item(name).map(MenuItem::lore).orElse(List.of());
    }

    private static Long number(List<String> lore, TextPattern pattern, String group) {
        String value = find(lore, pattern, group);
        return value == null ? null : Long.valueOf(value.replace(",", "").replace(".", ""));
    }

    private static String find(List<String> lore, TextPattern pattern, String group) {
        for (String line : lore) {
            var match = pattern.compiled().matcher(line.strip());
            if (match.matches()) return match.group(group);
        }
        return null;
    }
}
