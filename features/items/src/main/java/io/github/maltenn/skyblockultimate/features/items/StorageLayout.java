package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.Optional;

final class StorageLayout {
    static final int ENDER_FIRST_SLOT = 9;
    static final int ENDER_PAGES = 9;
    static final int BACKPACK_FIRST_SLOT = 27;
    static final int BACKPACK_SLOTS = 18;
    static final int CONTENT_FIRST_SLOT = 9;

    private StorageLayout() {}

    enum Kind {
        ENDER("ender_chest", ENDER_PAGES), BACKPACK("backpack", BACKPACK_SLOTS);

        final String id;
        final int limit;

        Kind(String id, int limit) {
            this.id = id;
            this.limit = limit;
        }
    }

    record PageId(Kind kind, int number) {
        String label() {
            return (kind == Kind.ENDER ? "Ender Chest " : "Backpack ") + number;
        }

        String key() {
            return (kind == Kind.ENDER ? "ender." : "backpack.") + number;
        }
    }

    static Optional<PageId> pageAt(int storageSlot) {
        if (storageSlot >= ENDER_FIRST_SLOT && storageSlot < ENDER_FIRST_SLOT + ENDER_PAGES) {
            return Optional.of(new PageId(Kind.ENDER, storageSlot - ENDER_FIRST_SLOT + 1));
        }
        if (storageSlot >= BACKPACK_FIRST_SLOT && storageSlot < BACKPACK_FIRST_SLOT + BACKPACK_SLOTS) {
            return Optional.of(new PageId(Kind.BACKPACK, storageSlot - BACKPACK_FIRST_SLOT + 1));
        }
        return Optional.empty();
    }

    static boolean pane(String itemId) {
        return itemId.endsWith("stained_glass_pane");
    }

    /**
     * Whether an overview icon stands for no page (locked, or no backpack in the slot). Live
     * /storage (2026-12-17 playtest) shows unlocked Ender Chest pages as purple panes named
     * "Ender Chest Page N", so a pane only means "no page" when its name is not a page's.
     */
    static boolean noPage(MenuItem icon) {
        return pane(icon.itemId()) && !PAGE_NAME.matcher(icon.name().strip()).lookingAt();
    }

    private static final java.util.regex.Pattern PAGE_NAME =
            java.util.regex.Pattern.compile("(?i)(?:Ender Chest Page|Backpack Slot) \\d+");

    static boolean validSize(int size) {
        return size >= 9 && size <= 45 && size % 9 == 0;
    }
}
