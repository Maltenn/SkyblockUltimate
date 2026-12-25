package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.regex.Pattern;

/** Menu buttons that borrow a real item as their picture: "Loadout 1" is a helmet, "Wheat XXIII" is wheat. */
final class MenuPicture {
    private static final Pattern COUNT = Pattern.compile(" x[0-9][0-9,]*$");

    private MenuPicture() {}

    /** True for a stack without a rarity line under another name than the item's own. Nobody sells those. */
    static boolean is(SkyblockItem item, Prices prices) {
        if (item.rarity().isPresent() || item.pet().isPresent()) return false;
        String shown = COUNT.matcher(item.name().strip()).replaceFirst("");
        return prices.nameForId(item.id()).filter(name -> !name.strip().equalsIgnoreCase(shown)).isPresent();
    }
}
