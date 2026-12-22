package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.CakePatterns.*;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.*;

record CakeRead(CakeYears years, int bonus) {
    static String place(String title, String island) {
        if (BAG.compiled().matcher(title).matches()) return "bag";
        var ender = ENDER.compiled().matcher(title);
        if (ender.matches()) return "ender:" + Objects.requireNonNullElse(ender.group("page"), "1");
        var pack = PACK.compiled().matcher(title);
        if (pack.matches()) return "backpack:" + pack.group("slot");
        if (CHEST.compiled().matcher(title).matches() && "private_island".equals(Islands.id(island))) return "chest";
        return null;
    }

    static CakeRead scan(Collection<SkyblockItem> items) {
        var years = new TreeSet<Integer>();
        int bonus = -1;
        for (var item : items) {
            if (item.id().equals("NEW_YEAR_CAKE")) {
                item.number("new_years_cake").map(Number::intValue).filter(y -> y > 0 && y <= CakeYears.MAX)
                        .ifPresent(years::add);
            } else if (item.id().equals("NEW_YEAR_CAKE_BAG")) {
                int health = health(item.lore());
                if (health >= 0) bonus = health;
            }
        }
        return new CakeRead(years.isEmpty() ? CakeYears.EMPTY : new CakeYears(years), bonus);
    }

    static int health(List<String> lore) {
        for (String line : lore) {
            var match = BONUS.compiled().matcher(line);
            if (match.matches()) return number(match.group("health"));
        }
        return -1;
    }

    static int year(MenuItem item) {
        if (!item.skyblockId().orElse("NEW_YEAR_CAKE").equals("NEW_YEAR_CAKE")) return -1;
        var match = NAME.compiled().matcher(item.name());
        return match.matches() ? number(match.group("year")) : -1;
    }

    private static int number(String text) {
        try {
            return Integer.parseInt(text.replace(",", ""));
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }
}
