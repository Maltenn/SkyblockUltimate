package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.GummyPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class EffectPatterns {
    private static final String TIME = "(?<time>\\d{1,6}:[0-5]\\d(?::[0-5]\\d)?|\\d{1,6}[dhms](?: *\\d{1,6}[dhms]){0,3})";
    private static final String HINT = "(?: Press TAB or type /effects to view your active effects!)?";
    /** Source: SkyHanni EffectApi.kt; OBSERVED */
    static final TextPattern GOD = TextPattern.anchored("effects.god_potion", "God Potion grants",
            "[^:]*God Potion grants you powers for " + TIME + "!" + HINT,
            "GULP! God Potion grants you powers for 28h 48m!",
            "GULP! The God Potion grants you powers for 28h 48m!",
            "SIP! The God Potion grants you powers for 28h 48m!",
            "SLURP! The God Potion grants you powers for 28h 48m!");
    // Consume the hint outside the captures so it never becomes part of a name.
    /** Source: SkyHanni CompactSplashPotionMessage.kt; OBSERVED */
    static final TextPattern GAINED = TextPattern.anchored("effects.gained", "You ",
            "(?:You drank an? |BUFF! You (?:have gained|splashed yourself with|were splashed by .+? with) )(?<name>[^!]+?)(?: for " + TIME + ")?!" + HINT,
            "You drank a Spelunker Potion!", "You drank an Agility Potion for 3m!",
            "BUFF! You have gained Agility IV! Press TAB or type /effects to view your active effects!",
            "BUFF! You splashed yourself with Wisp's Ice-Flavored Water I!",
            "BUFF! You have gained Mushed Glowy Tonic I!",
            "BUFF! You have gained Douce Pluie de Stinky Cheese I!",
            "BUFF! You have gained Harvest Harbinger V!",
            "BUFF! You have gained Poisoned Candy I!",
            "BUFF! You splashed yourself with Poisoned Candy I!",
            "BUFF! You were splashed by Alex with Poisoned Candy I!",
            "BUFF! You were splashed by Alex with Healing VIII!");
    /** Source: SkyHanni NonGodPotEffect.SMOLDERING; OBSERVED */
    static final TextPattern GUMMY = GummyPatterns.GUMMY;
    /** Source: SkyHanni NonGodPotEffectDisplay.kt; OBSERVED */
    static final TextPattern CLEARED = TextPattern.anchored("effects.cleared", "cleared all",
            "You cleared all of your active effects!" + HINT, "You cleared all of your active effects!");
    /** Source: SkyHanni EffectApi.kt (hot-chocolate-mixin-consume); OBSERVED */
    static final TextPattern MIXIN = TextPattern.anchored("effects.mixin_extended", " have been extended by ",
            "[^:]*The effects of the (?<name>.+? Mixin) have been extended by " + TIME + "!.*",
            "SCHLURP! The effects of the Hot Chocolate Mixin have been extended by 86h 24m! They will pause if your God Potion expires.",
            "SCHLURP! The effects of the Zombie Brain Mixin have been extended by 86h 24m!");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern EXPIRED = TextPattern.anchored("effects.expired", "has expired",
            "Your (?<name>.+?)(?: effect)? has expired[!.]?" + HINT, "Your Pest Repellent effect has expired!");
    /** Source: SkyHanni EffectApi.kt; OBSERVED */
    private static final TextPattern REMAINING = TextPattern.of("effects.remaining", "Remaining: *" + TIME,
            "Remaining: 1h 23m 45s",
            "Remaining: 105:01:34");
    /** The first icon of the menu; the filters and the pages leave the number alone. Source: live recording 2026-12-14; VERIFIED */
    private static final TextPattern ACTIVE = TextPattern.of("effects.active_count",
            "Currently Active: (?<count>\\d{1,4})", "Currently Active: 35");
    /** In place of the time. Source: live recording 2026-12-14 (Night Vision II); VERIFIED */
    private static final TextPattern INFINITE = TextPattern.of("effects.infinite", "Infinite", "Infinite");
    /** Source: SkyHanni EffectApi.kt; OBSERVED */
    private static final TextPattern TAB = TextPattern.of("effects.tab", "(?<name>[^:]+?)(?:: *| +)" + TIME,
            "God Potion: 4d", "Agility IV 12:34", "Hot Chocolate 1h 2m",
            "Smoldering Polarization I: 58s",
            "Wisp's Ice-Flavored Water I: 29m",
            "Mushed Glowy Tonic I 43m",
            "Wisp's Ice-Flavored Water I 10m",
            "Lushlilac Bonbon: 12h",
            "Prime Lushlilac Bonbon: 18h",
            "Prime Lushlilac Bonbon: 17h 58m");
    /** Source: SkyHanni EffectApi.kt; OBSERVED */
    private static final TextPattern COUNT = TextPattern.of("effects.footer_count",
            "(?i)You have (?<count>\\d{1,4}) non-god effects?\\.?", "You have 10 non-god effects.");
    /** Source: SkyHanni EffectApi.kt; OBSERVED */
    private static final TextPattern HEADER = TextPattern.of("effects.footer_header", "Active Effects:?(?: \\(\\d+\\))?", "Active Effects:",
            "Active Effects",
            "Active Effects: (2)");
    /** Source: SkyHanni JyrreTimer.kt event.winter.drank.jyrre; OBSERVED. The stat icon is a font glyph. */
    static final TextPattern JYRRE = TextPattern.anchored("effects.jyrre_consumed", "Refined Bottle of Jyrre",
            "You consumed an? Refined Bottle of Jyrre and gained \\+?(?<amount>\\d{1,4})[^\\w\\s]? Intelligence for " + TIME + "!",
            "You consumed a Refined Bottle of Jyrre and gained +300 Intelligence for 60m!",
            "You consumed a Refined Bottle of Jyrre and gained +300✎ Intelligence for 60m!",
            "You consumed a Refined Bottle of Jyrre and gained +300\uE003 Intelligence for 60m!");
    private static final String WORDS = "\\d{1,4} (?:days?|hours?|minutes?|seconds?)";
    /**
     * The footer's own line for the God Potion, in words and not as "God Potion: 4d".
     * Source: live recording 2026-12-14 ("4 days"); SkyHanni TabListReader.kt ("12 Hours"); VERIFIED
     */
    private static final TextPattern GOD_FOOTER = TextPattern.of("effects.footer_god",
            "(?i)You have a God Potion active! (?<timer>" + WORDS + "(?:,? " + WORDS + "){0,3})",
            "You have a God Potion active! 4 days", "You have a God Potion active! 12 Hours",
            "You have a God Potion active! 1 day, 3 hours");
    /** Source: live recording 2026-12-14 (between the count and the effects of the footer); VERIFIED */
    private static final TextPattern FOOTER_HINT = TextPattern.of("effects.footer_hint",
            "Use \"/effects\" to see (?:them|the effects)!", "Use \"/effects\" to see them!",
            "Use \"/effects\" to see the effects!");
    /**
     * The same two facts in one line while no God Potion runs. The number holds effects we do not list, so it stays unread.
     * Source: live recording 2026-12-29; VERIFIED
     */
    private static final TextPattern FOOTER_TOTAL = TextPattern.of("effects.footer_total",
            "You have \\d{1,4} active effects?\\. Use \"/effects\" to see them!",
            "You have 7 active effects. Use \"/effects\" to see them!");
    // Also tolerate a different article or stripped + and Wisdom symbols.
    /** Source: Feesh ConsumablesPublishers.kt; OBSERVED */
    static final TextPattern MOBY_DUCK_CONSUMED = TextPattern.anchored("effects.moby_duck_consumed", "Moby-Duck: Collector's Edition",
            "You consumed an? Moby-Duck: Collector's Edition and gained \\+?(?<amount>\\d{1,3})☯? Fishing Wisdom for " + TIME + "!",
            "You consumed a Moby-Duck: Collector's Edition and gained +30☯ Fishing Wisdom for 60m!");
    /** Source: Feesh ConsumablesTimer.kt; OBSERVED */
    static final TextPattern MOBY_DUCK_EXPIRING = TextPattern.anchored("effects.moby_duck_expiring", "Moby-Duck expires in",
            "Moby-Duck expires in (?<seconds>\\d{1,4})s",
            "Moby-Duck expires in 60s", "Moby-Duck expires in 10s", "Moby-Duck expires in 5s");
    /** Source: Feesh ConsumablesTimer.kt; OBSERVED */
    static final TextPattern MOBY_DUCK_EXPIRED = TextPattern.anchored("effects.moby_duck_expired", "Moby-Duck has expired",
            "Moby-Duck has expired!",
            "Moby-Duck has expired!");
    /** Source: Feesh SaltExpiredAlert.kt; OBSERVED */
    static final TextPattern SALT_EXPIRED = TextPattern.anchored("effects.salt_expired", "SALT: Your",
            "SALT: Your (?<name>.+?) has expired!",
            "SALT: Your Lushlilac has expired!");
    static final List<TextPattern> ALL = List.of(GOD, GAINED, GUMMY, CLEARED, MIXIN, EXPIRED,
            JYRRE, MOBY_DUCK_CONSUMED, MOBY_DUCK_EXPIRING, MOBY_DUCK_EXPIRED, SALT_EXPIRED,
            REMAINING, ACTIVE, INFINITE, TAB, COUNT, HEADER, GOD_FOOTER, FOOTER_HINT, FOOTER_TOTAL);
    /** Source: SkyHanni EffectApi.kt; OBSERVED */
    private static final TextPattern UNIT = TextPattern.of("effects.unit", "(\\d+)([dhms])", "12h");
    /** Source: SkyHanni EffectApi.kt (tab.repellent, Pests widget); OBSERVED */
    private static final TextPattern REPELLENT = TextPattern.of("effects.repellent",
            "(?i)Repellent: (?<tier>Regular|Max) \\(" + TIME + "\\)",
            "Repellent: MAX (12s)", "Repellent: Regular (58m)", "Repellent: Max (58m)");

    /** Source: SkyHanni EffectApi.kt; OBSERVED */
    private static final TextPattern TIER = TextPattern.of("effects.tier", " [IVXLC]+$", " IV");
    /** Source: no reference; UNVERIFIED */
    private static final TextPattern POTION = TextPattern.of("effects.potion", " Potion$", " Potion");

    private EffectPatterns() {}

    /**
     * @param full whether every running effect is listed, so a missing one has ended
     * @param godParts the effects of the God Potion, which stands in {@code times} as one
     */
    record Reading(Map<String, Long> times, boolean full, int count, Set<String> godParts) {
        Reading(Map<String, Long> times, boolean full, int count) {
            this(times, full, count, Set.of());
        }
    }

    /** The God Potion's effects run out together. So many at the same second are not separate potions. */
    private static final int GOD_PARTS = 4;

    static String name(String raw) {
        String clean = TIER.compiled().matcher(EverydayText.clean(raw)).replaceFirst("");
        // Chat, tab and menu may each name the bottle another way. It is one effect.
        if (clean.contains("Jyrre")) return EffectBook.JYRRE;
        return clean.equals("God Potion") ? clean : POTION.compiled().matcher(clean).replaceFirst("");
    }

    /** "4 days" or "1 day, 3 hours" in seconds. The game rounds down, so this is a lower bound. */
    private static long words(String timer) {
        long result = 0;
        String[] parts = timer.replace(",", "").split(" ");
        for (int i = 0; i + 1 < parts.length; i += 2) {
            result += Long.parseLong(parts[i]) * switch (Character.toLowerCase(parts[i + 1].charAt(0))) {
                case 'd' -> 86400;
                case 'h' -> 3600;
                case 'm' -> 60;
                default -> 1;
            };
        }
        return result;
    }

    static long seconds(String time) {
        int colon = time.indexOf(':');
        if (colon >= 0) {
            long seconds = 0;
            for (String part : time.split(":")) seconds = seconds * 60 + Long.parseLong(part);
            return seconds;
        }
        var parts = UNIT.compiled().matcher(time);
        long result = 0;
        while (parts.find()) {
            result += Long.parseLong(parts.group(1)) * switch (parts.group(2)) {
                case "d" -> 86400;
                case "h" -> 3600;
                case "m" -> 60;
                default -> 1;
            };
        }
        return result;
    }

    static Reading read(Menu menu) {
        if (!menu.type().equals("effects") || menu.items().isEmpty()) return null;
        Map<String, Long> times = new LinkedHashMap<>();
        int listed = 0, active = -1;
        for (var item : menu.items()) {
            for (String raw : item.lore()) {
                String line = EverydayText.clean(raw);
                var match = REMAINING.compiled().matcher(line);
                if (match.matches()) {
                    times.put(name(item.name()), seconds(match.group("time")));
                    listed++;
                    break;
                }
                if (INFINITE.compiled().matcher(line).matches()) listed++;
                var count = ACTIVE.compiled().matcher(line);
                if (count.matches()) active = Integer.parseInt(count.group("count"));
            }
        }
        // Another page, a filter, half a menu and a clicked icon that is gone for a moment all list fewer.
        return new Reading(times, listed == active, -1, godPotion(times));
    }

    /** Puts the God Potion in place of its effects. The menu has no icon of its own for it. */
    private static Set<String> godPotion(Map<String, Long> times) {
        Map<Long, Set<String>> together = new LinkedHashMap<>();
        times.forEach((name, seconds) -> {
            if (!EffectBook.group(name).equals("mixin") && !name.equals(EffectBook.GOD)) {
                together.computeIfAbsent(seconds, s -> new HashSet<>()).add(name);
            }
        });
        for (var entry : together.entrySet()) {
            if (entry.getValue().size() < GOD_PARTS) continue;
            times.keySet().removeAll(entry.getValue());
            times.putIfAbsent(EffectBook.GOD, entry.getKey());
            return entry.getValue();
        }
        return Set.of();
    }

    static Reading readTab(List<String> lines) {
        return lines(lines, true);
    }

    /** SkyHanni EffectApi reads the repellent from the Garden's Pests widget; only that line is an effect there. */
    static Reading readRepellent(List<String> lines) {
        Map<String, Long> times = new LinkedHashMap<>();
        for (String raw : lines) {
            var repellent = REPELLENT.compiled().matcher(EverydayText.clean(raw));
            if (repellent.matches()) {
                String suffix = repellent.group("tier").equalsIgnoreCase("max") ? " MAX" : "";
                times.put("Pest Repellent" + suffix, seconds(repellent.group("time")));
            }
        }
        return new Reading(times, false, -1);
    }

    static Reading readFooter(List<String> footer) {
        return lines(footer, false);
    }

    private static Reading lines(List<String> lines, boolean widget) {
        boolean active = widget;
        Map<String, Long> times = new LinkedHashMap<>();
        int count = -1;
        for (String raw : lines) {
            String line = EverydayText.clean(raw);
            var total = COUNT.compiled().matcher(line);
            if (total.matches()) count = Integer.parseInt(total.group("count"));
            else if (HEADER.compiled().matcher(line).matches()) active = true;
            else if (active) {
                var repellent = REPELLENT.compiled().matcher(line);
                if (repellent.matches()) {
                    String suffix = repellent.group("tier").equalsIgnoreCase("max") ? " MAX" : "";
                    times.put("Pest Repellent" + suffix, seconds(repellent.group("time")));
                    continue;
                }
                var god = widget ? null : GOD_FOOTER.compiled().matcher(line);
                if (god != null && god.matches()) {
                    times.put(EffectBook.GOD, words(god.group("timer")));
                    continue;
                }
                // The footer's effects follow this line; "Cookie Buff" ends them.
                if (!widget && (FOOTER_HINT.compiled().matcher(line).matches()
                        || FOOTER_TOTAL.compiled().matcher(line).matches())) continue;
                var match = TAB.compiled().matcher(line);
                if (!match.matches()) active = widget;
                else times.put(name(match.group("name")), seconds(match.group("time")));
            }
        }
        return new Reading(times, false, count);
    }
}
