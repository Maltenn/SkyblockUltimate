package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.Comparator;
import java.util.Locale;
import java.util.Optional;

final class StorageLayout {
    static final int ENDER_FIRST_SLOT = 9;
    static final int ENDER_PAGES = 9;
    static final int BACKPACK_FIRST_SLOT = 27;
    static final int BACKPACK_SLOTS = 18;
    static final int CONTENT_FIRST_SLOT = 9;
    static final int MOST_SLOTS = 45;

    private StorageLayout() {}

    enum Kind {
        ENDER("ender_chest", ENDER_PAGES), BACKPACK("backpack", BACKPACK_SLOTS), RIFT("rift_storage", 2),
        VAULT("personal_vault", 1);

        final String id;
        final int limit;

        Kind(String id, int limit) {
            this.id = id;
            this.limit = limit;
        }

        /** Part of what the Storage menu shows, so of the player's free slots. */
        boolean storage() {
            return this == ENDER || this == BACKPACK;
        }

        /** The menu slot its contents start at: above them lies a row of buttons, but not in the Bank's vault. */
        int first() {
            return this == VAULT ? 0 : CONTENT_FIRST_SLOT;
        }
    }

    /** In the order of the Storage menu, then the Rift's own pages and the Bank's vault. */
    record PageId(Kind kind, int number) implements Comparable<PageId> {
        String label() {
            if (kind == Kind.VAULT) return "Personal Vault";
            return switch (kind) {
                case ENDER -> "Ender Chest ";
                case BACKPACK -> "Backpack ";
                case RIFT -> "Rift Storage ";
                case VAULT -> "";
            } + number;
        }

        /** The label it is saved under. */
        String key() {
            return kind.name().toLowerCase(Locale.ROOT) + "." + number;
        }

        static Optional<PageId> of(String key) {
            for (Kind kind : Kind.values()) {
                for (int n = 1; n <= kind.limit; n++) {
                    var id = new PageId(kind, n);
                    if (id.key().equals(key)) return Optional.of(id);
                }
            }
            return Optional.empty();
        }

        /**
         * Opens it. Sources: the game's own line "Also accessible via /backpack 3" (recording 2026-12-14),
         * Skyblocker StorageOverlayScreen.java for both. Rift Storage and the vault have none.
         */
        Optional<MenuButton> open() {
            if (!kind.storage()) return Optional.empty();
            return Optional.of(new MenuButton("storage_" + key().replace('.', '_'), "Open " + label(),
                    kind == Kind.ENDER ? "minecraft:ender_chest" : "minecraft:chest",
                    (kind == Kind.ENDER ? "enderchest " : "backpack ") + number, MenuButtons.State.NORMAL, false));
        }

        @Override public int compareTo(PageId other) {
            return Comparator.comparing(PageId::kind).thenComparingInt(PageId::number).compare(this, other);
        }
    }

    /** What a page of {@code StorageStock} is called: "Backpack 3", "Personal Vault". */
    static String place(String storage, int number) {
        for (Kind kind : Kind.values()) if (kind.id.equals(storage)) return new PageId(kind, number).label();
        return storage;
    }

    /** Somebody else's vault, looked at through their profile. */
    static boolean visited(Menu menu) {
        return menu.items().stream().anyMatch(item -> item.skyblockId().isEmpty()
                && item.lore().stream().anyMatch(line -> StoragePatterns.VISITED.compiled().matcher(line.strip()).matches()));
    }

    /** The page a menu title names. */
    static Optional<PageId> page(String title) {
        var ender = StoragePatterns.ENDER.compiled().matcher(title);
        if (ender.matches()) return page(Kind.ENDER, ender.group("page"));
        var backpack = StoragePatterns.BACKPACK.compiled().matcher(title);
        if (backpack.matches()) return page(Kind.BACKPACK, backpack.group("slot"));
        if (StoragePatterns.VAULT.compiled().matcher(title).matches()) return page(Kind.VAULT, null);
        var rift = StoragePatterns.RIFT.compiled().matcher(title);
        return rift.matches() ? page(Kind.RIFT, rift.group("page")) : Optional.empty();
    }

    private static Optional<PageId> page(Kind kind, String number) {
        int n = number == null ? 1 : Integer.parseInt(number);
        return n <= kind.limit ? Optional.of(new PageId(kind, n)) : Optional.empty();
    }

    /** Why a page has no button from here. */
    static String elsewhere(PageId id) {
        return switch (id.kind()) {
            case RIFT -> "Opens in the Rift";
            case VAULT -> "Opens at the Banker";
            default -> "Not from the Rift";
        };
    }

    static boolean overview(String title) {
        return StoragePatterns.OVERVIEW.compiled().matcher(title).matches();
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
     * "Ender Chest Page N", so a pane only means "no page" when its name is not a page's. Gray dye is
     * the other placeholder (Skysoft StorageOverlayItems.kt).
     */
    static boolean noPage(MenuItem icon) {
        return (pane(icon.itemId()) || icon.itemId().equals("minecraft:gray_dye")) && !named(icon);
    }

    /** Whether an overview icon is called a page. "Locked Backpack Slot 3" is not, whatever item shows it. */
    static boolean named(MenuItem icon) {
        return ItemPatterns.PAGE_NAME.compiled().matcher(icon.name().strip()).matches();
    }

    static boolean validSize(int size) {
        return size >= 9 && size <= MOST_SLOTS && size % 9 == 0;
    }
}
