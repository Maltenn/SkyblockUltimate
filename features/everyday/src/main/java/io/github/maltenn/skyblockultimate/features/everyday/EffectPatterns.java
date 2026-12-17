package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Synthetic examples only. All wording is unverified. */
final class EffectPatterns {
    private static final String TIME = "(?<time>\\d{1,6}:[0-5]\\d|\\d{1,6}[dhms](?: *\\d{1,6}[dhms]){0,3})";
    private static final String HINT = "(?: Press TAB or type /effects to view your active effects!)?";
    static final TextPattern GOD = TextPattern.anchored("effects.god_potion", "God Potion grants",
            ".*God Potion grants you powers for " + TIME + "!" + HINT,
            "GULP! God Potion grants you powers for 28h 48m!");
    // Consume the hint outside the captures so it never becomes part of a name.
    static final TextPattern GAINED = TextPattern.anchored("effects.gained", "You ",
            "(?:You drank an? |BUFF! You have gained )(?<name>[^!]+?)(?: for " + TIME + ")?!" + HINT,
            "You drank a Spelunker Potion!", "You drank an Agility Potion for 3m!",
            "BUFF! You have gained Agility IV! Press TAB or type /effects to view your active effects!");
    static final TextPattern CLEARED = TextPattern.anchored("effects.cleared", "cleared all",
            "You cleared all of your active effects!" + HINT, "You cleared all of your active effects!");
    static final TextPattern EXPIRED = TextPattern.anchored("effects.expired", "has expired",
            "Your (?<name>.+?)(?: effect)? has expired[!.]?" + HINT, "Your Pest Repellent effect has expired!");
    private static final TextPattern REMAINING = TextPattern.of("effects.remaining", "Remaining: *" + TIME,
            "Remaining: 1h 23m 45s");
    private static final TextPattern PARTIAL = TextPattern.of("effects.partial",
            "(?i).*(?:filter|next page|previous page|page \\d+).*", "Filter: All", "Next Page");
    private static final TextPattern TAB = TextPattern.of("effects.tab", "(?<name>[^:]+?):? +" + TIME,
            "God Potion: 4d", "Agility IV 12:34", "Hot Chocolate 1h 2m");
    private static final TextPattern COUNT = TextPattern.of("effects.footer_count",
            "(?i)You have (?<count>\\d{1,4}) non-god effects?\\.?", "You have 10 non-god effects.");
    private static final TextPattern HEADER = TextPattern.of("effects.footer_header", "Active Effects:?", "Active Effects:");
    static final List<TextPattern> ALL = List.of(GOD, GAINED, CLEARED, EXPIRED, REMAINING, PARTIAL, TAB, COUNT, HEADER);
    private static final Pattern UNIT = Pattern.compile("(\\d+)([dhms])");

    private EffectPatterns() {}

    record Reading(Map<String, Long> times, boolean full, int count) {}

    static String name(String raw) {
        String clean = raw.replaceAll("\u00a7.", "").strip().replaceFirst(" [IVX]+$", "");
        return clean.equals("God Potion") ? clean : clean.replaceFirst(" Potion$", "");
    }

    static long seconds(String time) {
        int colon = time.indexOf(':');
        if (colon >= 0) return Long.parseLong(time.substring(0, colon)) * 60 + Long.parseLong(time.substring(colon + 1));
        var parts = UNIT.matcher(time);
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
        boolean full = true;
        for (var item : menu.items()) {
            if (PARTIAL.compiled().matcher(item.name()).matches()) full = false;
            for (String line : item.lore()) {
                var match = REMAINING.compiled().matcher(line.strip());
                if (match.matches()) {
                    times.put(name(item.name()), seconds(match.group("time")));
                    break;
                }
                if (line.strip().startsWith("Remaining:")) full = false;
            }
        }
        return new Reading(times, full, -1);
    }

    static Reading readTab(List<String> lines) {
        return lines(lines, true);
    }

    static Reading readFooter(List<String> footer) {
        return lines(footer, false);
    }

    private static Reading lines(List<String> lines, boolean widget) {
        boolean active = widget;
        Map<String, Long> times = new LinkedHashMap<>();
        int count = -1;
        for (String raw : lines) {
            String line = raw.strip();
            var total = COUNT.compiled().matcher(line);
            if (total.matches()) count = Integer.parseInt(total.group("count"));
            else if (HEADER.compiled().matcher(line).matches()) active = true;
            else if (active) {
                var match = TAB.compiled().matcher(line);
                if (!match.matches()) active = widget;
                else times.put(name(match.group("name")), seconds(match.group("time")));
            }
        }
        return new Reading(times, false, count);
    }
}
