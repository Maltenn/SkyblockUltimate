package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.regex.Matcher;

/** Provisional wording until a private island recording is available. */
final class BeaconPatterns {
    private static final String PREFIX = "menu.island_beacon.";
    private static final String ROMAN = "I{1,3}|IV|V";
    /** Source: SkyHanni BeaconPower.kt; OBSERVED */
    private static final TextPattern TITLE = TextPattern.of(PREFIX + "title",
            "Beacon(?: (?:" + ROMAN + "))?", "Beacon", "Beacon V");
    /** Source: SkyHanni BeaconPower.kt; OBSERVED */
    private static final TextPattern LEFT = TextPattern.of(PREFIX + "power_left",
            "(?i)(?:(?:Beacon )?Power(?: Left| Remaining)?|Remaining Power|Time (?:Left|Remaining)): *(?=\\d)"
                    + "(?:(?<d>\\d{1,6})d *)?(?:(?<h>\\d{1,6})h *)?(?:(?<m>\\d{1,6})m *)?(?:(?<s>\\d{1,6})s)?",
            "Power Remaining: 1d 4h 20m 2s", "Power: 42s",
            "Power Remaining: 0d 5h 53m 12s");
    /** Source: SkyHanni BeaconPower.kt; OBSERVED */
    private static final TextPattern OFF = TextPattern.of(PREFIX + "power_off",
            "(?i)(?:Beacon Deactivated - No Power Remaining|(?:Status: |Power: )?(?:No Power|Deactivated)|Power: (?:Inactive|Empty)|"
                    + "(?:(?:This|Your|The) )?Beacon (?:is (?:currently )?deactivated(?: due to lack of power)?"
                    + "|has no power|is out of power))[!.]?",
            "Status: Deactivated", "This Beacon has no power!",
            "Beacon Deactivated - No Power Remaining");
    /** Source: SkyHanni BeaconPower.kt; OBSERVED */
    private static final TextPattern STAT = TextPattern.of(PREFIX + "stat",
            "(?i)(?:Current(?: Boosted)?|Boosted|Selected|Active|Profile|Current Profile) Stat: *(?<stat>\\S.*)",
            "Boosted Stat: +5 ✯ Magic Find", "Current Stat: +3 ❁ Strength",
            "Current Stat: +5✯ Magic Find", "Current Stat: +5 Magic Find");
    /** Source: SkyHanni ActiveBeaconEffect.kt; OBSERVED */
    private static final TextPattern MENU = TextPattern.of(PREFIX + "stat_menu",
            "(?:Beacon )?Profile Stat Upgrades", "Profile Stat Upgrades", "Beacon Profile Stat Upgrades");
    /** Source: SkyHanni ActiveBeaconEffect.kt; OBSERVED */
    private static final TextPattern ACTIVE = TextPattern.of(PREFIX + "stat_active",
            "(?i)(?:[✔✓] )?(?:Status: |Currently )?(?:Active(?: stat boost)?|Selected)[!.]?", "Currently selected!", "Status: Active",
            "Active stat boost!");
    /** Source: no reference; UNVERIFIED */
    private static final TextPattern TIER = TextPattern.of(PREFIX + "tier",
            "Beacon (?<tier>" + ROMAN + ")", "Beacon II", "Beacon IV");
    static final List<TextPattern> ALL = List.of(TITLE, LEFT, OFF, STAT, MENU, ACTIVE, TIER);

    private BeaconPatterns() {}

    record Reading(Long secondsLeft, boolean off, String stat, Integer tier) {}

    static boolean relevant(Menu menu) {
        String title = EverydayText.clean(menu.title());
        return TITLE.compiled().matcher(title).matches() || MENU.compiled().matcher(title).matches();
    }

    static Reading read(Menu menu) {
        String title = EverydayText.clean(menu.title());
        if (!TITLE.compiled().matcher(title).matches()) return null;
        Integer tier = tier(title);
        String stat = null;
        Long seconds = null;
        boolean off = false;
        for (var item : menu.items()) {
            if (tier == null) tier = tier(EverydayText.clean(item.name()));
            for (String raw : item.lore()) {
                String line = EverydayText.clean(raw);
                Matcher time = LEFT.compiled().matcher(line);
                if (time.matches()) {
                    seconds = part(time, "d") * 86400 + part(time, "h") * 3600
                            + part(time, "m") * 60 + part(time, "s");
                }
                if (OFF.compiled().matcher(line).matches()) off = true;
                Matcher boost = STAT.compiled().matcher(line);
                if (boost.matches()) stat = boost.group("stat");
            }
        }
        if (off == (seconds != null)) return null; // Missing or contradictory power data.
        return new Reading(seconds, off, stat, tier);
    }

    static String activeStat(Menu menu) {
        if (!choosing(menu)) return null;
        for (var item : menu.items()) {
            if (active(item)) return EverydayText.clean(item.name());
        }
        return null;
    }

    static boolean choosing(Menu menu) {
        return MENU.compiled().matcher(EverydayText.clean(menu.title())).matches();
    }

    static boolean active(MenuItem item) {
        for (String line : item.lore()) {
            if (ACTIVE.compiled().matcher(EverydayText.clean(line)).matches()) return true;
        }
        return false;
    }

    private static Integer tier(String name) {
        Matcher match = TIER.compiled().matcher(name);
        if (!match.matches()) return null;
        return switch (match.group("tier")) {
            case "IV" -> 4;
            case "V" -> 5;
            default -> match.group("tier").length();
        };
    }

    private static long part(Matcher time, String group) {
        return time.group(group) == null ? 0 : Long.parseLong(time.group(group));
    }
}
