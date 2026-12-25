package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.*;

/** What one Shiny Orb gave besides its token. Items by display name. */
record PigLoot(long coins, long xp, Map<String, Long> items) {
    private static final List<String> LEVELS = List.of("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X");

    static PigLoot read(String text) {
        long coins = 0, xp = 0;
        var items = new LinkedHashMap<String, Long>();
        // A comma inside a number has no space after it.
        for (String part : text.split(", (?:and )?")) {
            var money = ShinyPigPatterns.COINS.compiled().matcher(part);
            var skill = ShinyPigPatterns.XP.compiled().matcher(part);
            var item = ShinyPigPatterns.ITEM.compiled().matcher(part);
            if (money.matches()) coins += number(money.group("amount"));
            else if (skill.matches()) xp += number(skill.group("amount"));
            else if (item.matches()) items.merge(item.group("name"),
                    item.group("count") == null ? 1 : number(item.group("count")), Long::sum);
        }
        return new PigLoot(coins, xp, items);
    }

    private static long number(String text) {
        return Long.parseLong(text.replace(",", ""));
    }

    /** The worth of one, empty when there is no price for it. */
    static OptionalDouble worth(String name, Prices prices) {
        var id = prices.idForName(name);
        if (id.isPresent()) return prices.worthOf(id.get());
        int space = name.lastIndexOf(' ');
        int level = space < 0 ? 0 : LEVELS.indexOf(name.substring(space + 1)) + 1;
        if (level == 0) return OptionalDouble.empty();
        return prices.worthOf("ENCHANTMENT_" + name.substring(0, space).toUpperCase(Locale.ROOT)
                .replace(' ', '_').replace('-', '_') + "_" + level);
    }
}
