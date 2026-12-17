package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** All wording unverified pending a live capture. */
final class TowerPatterns {
    static final String MENU = "chocolate_factory";
    private static final Pattern COLORS = Pattern.compile("§[0-9a-fk-orxA-FK-ORX]");
    private static final String TIME = "(?=\\d)(?:(?<h>\\d{1,4})h *)?(?:(?<m>\\d{1,4})m *)?(?:(?<s>\\d{1,4})s)?";
    private static final TextPattern ITEM = TextPattern.of("time_tower.item", "Time Tower.*", "Time Tower VII");
    private static final TextPattern COUNT = TextPattern.of("time_tower.charges",
            "Charges: (?<count>\\d{1,3})/(?<max>[1-9]\\d{0,2})", "Charges: 2/3");
    private static final TextPattern NEXT = TextPattern.of("time_tower.next", "Next Charge: " + TIME,
            "Next Charge: 5h 12m 3s", "Next Charge: 3s");
    private static final TextPattern ACTIVE = TextPattern.of("time_tower.active", "Status: ACTIVE " + TIME,
            "Status: ACTIVE 45m 12s");
    private static final TextPattern OFF = TextPattern.of("time_tower.inactive", "Status: INACTIVE", "Status: INACTIVE");
    static final TextPattern ACTIVATED = TextPattern.anchored("time_tower.activated", "TIME TOWER!",
            "TIME TOWER! Your Chocolate Factory production has increased by \\+\\d+(?:\\.\\d+)?x for 1h!",
            "TIME TOWER! Your Chocolate Factory production has increased by +0.7x for 1h!");
    static final TextPattern EXPIRED = TextPattern.anchored("time_tower.expired", "Time Tower",
            "Your Time Tower has deactivated!", "Your Time Tower has deactivated!");
    static final List<TextPattern> ALL = List.of(ITEM, COUNT, NEXT, ACTIVE, OFF, ACTIVATED, EXPIRED);

    private TowerPatterns() {}

    record Reading(Integer charges, Integer max, Long nextChargeSeconds, Long activeSeconds) {}

    static Reading read(Menu menu) {
        if (!MENU.equals(menu.type())) return null;
        for (var item : menu.items()) {
            if (!ITEM.compiled().matcher(clean(item.name())).matches()) continue;
            var lore = item.lore().stream().map(TowerPatterns::clean).toList();
            Matcher count = find(COUNT, lore);
            Integer charges = count == null ? null : Integer.valueOf(count.group("count"));
            Integer max = count == null ? null : Integer.valueOf(count.group("max"));
            if (charges != null && charges > max) return null;
            Long active = seconds(find(ACTIVE, lore));
            if (find(OFF, lore) != null) active = 0L;
            return new Reading(charges, max, seconds(find(NEXT, lore)), active);
        }
        return null;
    }

    private static String clean(String line) {
        return COLORS.matcher(line).replaceAll("").strip();
    }

    private static Matcher find(TextPattern pattern, List<String> lines) {
        for (String line : lines) {
            Matcher m = pattern.compiled().matcher(line);
            if (m.matches()) return m;
        }
        return null;
    }

    private static Long seconds(Matcher m) {
        return m == null ? null : part(m, "h") * 3600 + part(m, "m") * 60 + part(m, "s");
    }

    private static long part(Matcher m, String unit) {
        return m.group(unit) == null ? 0 : Long.parseLong(m.group(unit));
    }
}
