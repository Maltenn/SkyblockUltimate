package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.OptionalDouble;

/** What one Shiny Orb gave besides its token. Items by display name. */
record PigLoot(long coins, long xp, Map<String, Long> items) {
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
        var book = ProductNames.guess(name);
        return book.isPresent() ? prices.worthOf(book.get()) : OptionalDouble.empty();
    }
}
