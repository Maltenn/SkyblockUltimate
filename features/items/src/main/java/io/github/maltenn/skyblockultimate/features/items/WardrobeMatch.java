package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.List;
import java.util.Optional;

record WardrobeMatch(Optional<Integer> set, boolean mixed) {
    static WardrobeMatch find(WardrobeBook book, List<Optional<SkyblockItem>> worn) {
        boolean any = false;
        // Numeric order breaks ties when duplicate sets lack unique identifiers.
        for (var entry : book.known(SetBook.Kind.ARMOR)) {
            if (!entry.usable()) continue;
            int matches = 0;
            for (int i = 0; i < 4; i++) {
                var piece = entry.pieces().get(i);
                var item = worn.get(i).orElse(null);
                if (item == null || piece.empty()) continue;
                if (piece.uuid().isPresent() && item.uuid().isPresent()
                        ? piece.uuid().equals(item.uuid())
                        : piece.skyblockId().equals(item.id()) && piece.name().equals(item.name())) matches++;
            }
            if (matches == 4) return new WardrobeMatch(Optional.of(entry.number()), false);
            any |= matches > 0;
        }
        return new WardrobeMatch(Optional.empty(), any);
    }
}
