package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.item.MenuKeys;
import io.github.maltenn.skyblockultimate.api.item.MenuKeys.Key;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.OptionalInt;

/**
 * The arrow keys turn the pages of SkyBlock's menus: one press, one click on the menu's own page button. Off by default,
 * since the game itself uses the arrow keys to step from slot to slot.
 */
@RegisterFeature(id = "items.page_keys", rating = RulesRating.GREY, enabledByDefault = false)
public final class PageKeys implements Feature {
    static final Id ID = Id.of("items.page_keys");

    @Override
    public void activate(FeatureContext context) {
        context.own(context.service(MenuKeys.class).answer(ID, PageKeys::slot));
    }

    /** The one page button of this menu, or empty: none, or two that look alike. */
    static OptionalInt slot(Key key, Menu menu) {
        // A chest of the player can hold an item with any name.
        if ("storage_chest".equals(menu.type()) || ItemPatterns.PLAIN_CHEST.compiled().matcher(menu.title()).matches()) {
            return OptionalInt.empty();
        }
        OptionalInt found = OptionalInt.empty();
        for (MenuItem item : menu.items()) {
            if (!button(key, item)) continue;
            if (found.isPresent()) return OptionalInt.empty();
            found = OptionalInt.of(item.slot());
        }
        return found;
    }

    private static boolean button(Key key, MenuItem item) {
        boolean next = key == Key.NEXT_PAGE;
        // Every item a player owns has a SkyBlock id, also a renamed one. A button has none.
        if (item.skyblockId().isPresent()) return false;
        return switch (item.itemId()) {
            case "minecraft:arrow" -> (next ? ItemPatterns.NEXT_PAGE : ItemPatterns.PREVIOUS_PAGE)
                    .compiled().matcher(item.name()).matches();
            case "minecraft:player_head" -> (next ? ItemPatterns.NEXT_STORAGE_PAGE : ItemPatterns.PREVIOUS_STORAGE_PAGE)
                    .compiled().matcher(item.name()).matches();
            default -> false;
        };
    }
}
