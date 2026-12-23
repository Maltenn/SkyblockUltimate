package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * An open container menu.
 *
 * @param type the menu type the title was recognised as, for example {@code bazaar} or
 *     {@code your_skills}; {@code unknown} when no built-in type matched. The list of types is in
 *     docs/game-state.md.
 * @param title the title without colour codes
 * @param titleDetail the part of the title that varies, when the type's pattern has one (the item
 *     name in a Bazaar item view, the minion name), else empty
 * @param slots number of slots, not counting the player's inventory
 * @param items the non-empty slots; empty until the contents arrive, shortly after opening
 */
@Experimental
public record Menu(String type, String title, Optional<String> titleDetail, int slots, List<MenuItem> items) {
    public static final String UNKNOWN = "unknown";

    public Menu {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(titleDetail, "titleDetail");
        items = List.copyOf(items);
    }

    /** True for recognised SkyBlock menus. Ordinary storage has a type but is a vanilla screen. */
    public boolean known() {
        return !UNKNOWN.equals(type) && !"storage_chest".equals(type);
    }

    /** The item in a slot, if that slot is not empty. */
    public Optional<MenuItem> item(int slot) {
        // Hypixel fills its menus, so the item is nearly always at its own index.
        if (slot >= 0 && slot < items.size() && items.get(slot).slot() == slot) {
            return Optional.of(items.get(slot));
        }
        for (MenuItem item : items) {
            if (item.slot() == slot) {
                return Optional.of(item);
            }
        }
        return Optional.empty();
    }

    /** The first item with this display name. */
    public Optional<MenuItem> item(String name) {
        for (MenuItem item : items) {
            if (item.name().equals(name)) {
                return Optional.of(item);
            }
        }
        return Optional.empty();
    }
}
