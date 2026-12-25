package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.regex.Pattern;

/** Menu buttons that borrow a real item as their picture: "Loadout 1" is a helmet, "Wheat XXIII" is wheat. */
final class MenuPicture {
    private static final Pattern COUNT = Pattern.compile(" x[0-9][0-9,]*$");

    private MenuPicture() {}

    /**
     * True for a stack without a rarity line under another name than the item's own. Nobody sells those. The Bazaar
     * shows its goods without that line too: a book goes by its enchantment ("Wise V"), an order by "BUY Wheat".
     */
    static boolean is(SkyblockItem item, Prices prices) {
        if (item.rarity().isPresent() || item.pet().isPresent()) return false;
        // Books, runes, potions and shards share one id and have a price of their own.
        if (!prices.priceKey(item).equalsIgnoreCase(item.id())) return false;
        String name = item.name().strip();
        var order = OrderPatterns.NAME.compiled().matcher(name);
        String shown = ProductNames.withoutIcon(COUNT.matcher(order.matches() ? order.group("product") : name).replaceFirst(""));
        return prices.nameForId(item.id()).map(own -> ProductNames.withoutIcon(own.strip()))
                .filter(own -> !own.equalsIgnoreCase(shown)).isPresent();
    }
}
