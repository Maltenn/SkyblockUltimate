package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.PageId;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.Predicate;

/** Which slots of an open menu hold what somebody looks for. */
final class MenuMarks {
    private MenuMarks() {}

    /** Full items omit empty slots and buttons: both lists are in slot order. Nothing while the menu is half changed. */
    static Set<Integer> slots(Menu menu, List<SkyblockItem> all, Predicate<SkyblockItem> wanted) {
        var slots = new HashSet<Integer>();
        var full = all.iterator();
        for (var slot : menu.items()) {
            if (slot.skyblockId().isEmpty()) continue;
            if (!full.hasNext()) return Set.of();
            var item = full.next();
            if (!slot.skyblockId().get().equals(item.id())) return Set.of();
            if (wanted.test(item)) slots.add(slot.slot());
        }
        return slots;
    }

    /** The button of a page in the Storage menu. */
    static OptionalInt overview(PageId page) {
        return page == null || !page.kind().storage() ? OptionalInt.empty() : OptionalInt.of(page.number() - 1
                + (page.kind() == StorageLayout.Kind.ENDER ? StorageLayout.ENDER_FIRST_SLOT : StorageLayout.BACKPACK_FIRST_SLOT));
    }

    /** Menus that show things the player keeps, besides the storage pages. */
    static boolean keeps(Menu menu) {
        return List.of("storage_chest", "wardrobe", "accessory_bag").contains(menu.type());
    }
}
