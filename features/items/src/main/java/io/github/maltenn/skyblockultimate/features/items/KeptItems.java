package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.StorageStock;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.features.items.SetBook.Kind;
import io.github.maltenn.skyblockultimate.features.items.SetBook.State;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * What the wardrobe, the Accessory Bag and the equipment slots held when they were last seen, for the storage search.
 *
 * @param unread pages the place has that nobody has looked at
 */
record KeptItems(List<Item> items, int unread) {
    static final ValueKey<KeptItems> WARDROBE = ValueKey.of("items.kept_wardrobe", KeptItems.class);
    static final ValueKey<KeptItems> ACCESSORIES = ValueKey.of("items.kept_accessories", KeptItems.class);
    static final ValueKey<KeptItems> EQUIPMENT = ValueKey.of("items.kept_equipment", KeptItems.class);

    KeptItems {
        items = List.copyOf(items);
    }

    /**
     * @param name empty where only the id is remembered
     * @param tip the name and lore with colour codes, empty when they were not kept
     * @param spot where in that place it lies
     * @param page the menu page, from 1
     * @param armor an armor piece, not equipment
     * @param worn whether it is in the set the player wears, so it is seen twice
     * @param seenMillis epoch ms, -1 when that was not noted
     * @param color as {@link PieceColor} writes it
     */
    record Item(String id, String name, List<String> tip, Optional<String> fingerprint, String spot, int page,
                boolean armor, boolean worn, long seenMillis, int color) {
        Item(String id, String name, List<String> tip, Optional<String> fingerprint, String spot, int page,
                boolean armor, boolean worn, long seenMillis) {
            this(id, name, tip, fingerprint, spot, page, armor, worn, seenMillis, PieceColor.NONE);
        }
    }

    static KeptItems of(WardrobeBook book) {
        var items = new ArrayList<Item>();
        for (Kind kind : List.of(Kind.ARMOR, Kind.EQUIPMENT)) {
            boolean armor = kind == Kind.ARMOR;
            for (var set : book.known(kind)) {
                for (var piece : set.pieces()) {
                    if (piece.empty()) continue;
                    items.add(new Item(piece.skyblockId(), piece.name(), List.of(),
                            piece.uuid().map(StorageStock::fingerprint), (armor ? "Set " : "Equipment set ") + set.number(),
                            set.page(), armor, set.state() == State.EQUIPPED, book.seenMillis(kind, set.page()),
                            piece.color()));
                }
            }
        }
        return new KeptItems(items, 0);
    }

    static KeptItems of(AccessoryBook book) {
        var items = new ArrayList<Item>();
        book.pages.forEach((number, page) -> {
            long seen = book.times.containsKey(number) ? book.times.get(number) * 1000
                    : book.count == 1 && book.readAt > 0 ? book.readAt * 1000 : -1;
            for (var owned : page.owned()) {
                items.add(new Item(owned.id(), "", List.of(), Optional.empty(), "Page " + number, number, false, false, seen));
            }
        });
        return new KeptItems(items, book.count - book.pages.size());
    }

    static KeptItems of(WornBook book, String context) {
        var items = new ArrayList<Item>();
        for (var kind : WornKind.values()) {
            var slot = book.slot(context, kind);
            if (slot.state() != WornSlot.State.WORN) continue;
            items.add(new Item(slot.skyblockId().orElse(""), slot.name(), slot.tip(), Optional.empty(), "Equipment", 1,
                    false, true, slot.seenMillis()));
        }
        return new KeptItems(items, 0);
    }
}
