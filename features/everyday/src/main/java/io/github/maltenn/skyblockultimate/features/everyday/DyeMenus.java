package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.features.everyday.DyeTable.Dye;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.ToIntFunction;

/** Vincent's two menus: which dyes the year favours, and how many of each the player got before. */
final class DyeMenus {
    private DyeMenus() {}

    /** The line breaks in the middle of it. Source: DyeAddons DyeEventHandler.kt; OBSERVED */
    static final TextPattern BOOST = TextPattern.anchored("menu.dyes.boost", "as common during",
            "This dye is\\s*(?<times>\\d+)x as common during SkyBlock Year\\s*(?<year>[\\d,]+)!?",
            "This dye is 2x as common during SkyBlock Year 374!", "This dye is 3x as common during SkyBlock Year 535!");

    /** Source: DyeAddons DyeMenuHighlight.kt; OBSERVED */
    static final TextPattern HAD = TextPattern.anchored("menu.dye_guide.had", "You've",
            "You've (?:dropped|bought): *(?<count>[\\d,]+)", "You've dropped: 0", "You've bought: 1");

    /** The dyes that a page of Vincent's shop says are more common in {@code year}, by id. */
    static Map<String, Integer> boosts(Menu menu, int year) {
        if (!menu.title().contains("Dyes")) return Map.of();
        return read(menu, item -> {
            var match = BOOST.compiled().matcher(String.join(" ", item.lore()).replaceAll(" {2,}", " "));
            return match.find() && number(match.group("year")) == year ? number(match.group("times")) : 0;
        }, 2);
    }

    /** Dropped and bought together, by id, for the dyes on this page of the guide. */
    static Map<String, Integer> had(Menu menu) {
        if (!menu.title().contains("Dye Guide")) return Map.of();
        return read(menu, item -> {
            int count = -1;
            for (String line : item.lore()) {
                var match = HAD.compiled().matcher(line.strip());
                if (match.matches()) count = Math.max(0, count) + number(match.group("count"));
            }
            return count;
        }, 0);
    }

    private static Map<String, Integer> read(Menu menu, ToIntFunction<MenuItem> value, int least) {
        var all = new LinkedHashMap<String, Integer>();
        for (var item : menu.items()) {
            var dye = DyeTable.byName(item.name()).map(Dye::id);
            if (dye.isEmpty()) continue;
            int found = value.applyAsInt(item);
            if (found >= least) all.put(dye.get(), found);
        }
        return all;
    }

    private static int number(String digits) {
        try {
            return Integer.parseInt(digits.replace(",", ""));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
