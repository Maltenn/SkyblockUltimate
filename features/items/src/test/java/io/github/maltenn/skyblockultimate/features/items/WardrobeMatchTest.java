package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SetBook.Kind.*;
import static io.github.maltenn.skyblockultimate.features.items.WardrobeFixtures.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;

class WardrobeMatchTest {
    @Test void uuidFallbackMixedAndEmpty() {
        var menu = page(1, 3);
        var book = new WardrobeBook();
        read(book, menu);
        for (boolean uuid : List.of(true, false)) {
            List<Optional<SkyblockItem>> worn = new ArrayList<>();
            for (int i = 6; i < 36; i += 9) worn.add(Optional.of(item(menu.item(i).orElseThrow(), uuid)));
            assertEquals(new WardrobeMatch(Optional.of(7), false), WardrobeMatch.find(book, worn));
            worn.set(0, Optional.empty());
            assertEquals(new WardrobeMatch(Optional.empty(), true), WardrobeMatch.find(book, worn));
        }
        assertEquals(new WardrobeMatch(Optional.empty(), false), WardrobeMatch.find(book, Collections.nCopies(4, Optional.empty())));
    }

    @Test void duplicateColumnsPreferLowerNumber() {
        var menu = page(1, 3);
        var slots = new ArrayList<>(menu.items());
        List<Optional<SkyblockItem>> worn = new ArrayList<>();
        for (int i = 0; i < 36; i += 9) {
            var s = slots.get(i);
            worn.add(Optional.of(item(s, true)));
            slots.set(i + 1, new io.github.maltenn.skyblockultimate.api.skyblock.MenuItem(i + 1,
                    s.itemId(), s.skyblockId(), 1, s.name(), s.lore()));
        }
        var book = new WardrobeBook();
        read(book, new Menu(menu.type(), menu.title(), menu.titleDetail(), 54, slots));
        assertEquals(Optional.of(1), WardrobeMatch.find(book, worn).set());
    }
}
