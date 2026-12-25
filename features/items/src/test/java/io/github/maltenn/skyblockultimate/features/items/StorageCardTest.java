package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.StorageLayout.*;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.items.StoragePage.Slot;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;

class StorageCardTest {
    private final PageId id = new PageId(Kind.ENDER, 3);

    private StoragePage page(int size) {
        return new StoragePage(id, "Ender Chest", size, List.of(
                new Slot(0, "minecraft:diamond", Optional.of("DIAMOND"), 32, "Diamond"),
                new Slot(2, "minecraft:stone", Optional.of("STONE"), 1, "Stone")), 100);
    }

    @Test
    void gridPreservesPositionsAndOnlyStacksGetCounts() {
        assertEquals(5, StorageCard.grid(page(45)).children().size());
        var grid = StorageCard.grid(page(9));
        assertEquals(1, grid.children().size());
        var cells = ((Element.Flow) grid.children().getFirst()).children();
        assertEquals(9, cells.size());
        assertEquals(new Element.Spacer(16, 16), cells.get(1));
        var stack = (Element.Stack) cells.getFirst();
        assertEquals(new Element.ItemIcon("DIAMOND|minecraft:diamond", 16), stack.children().getFirst());
        assertEquals(Element.text("32").withScale(0.75f), stack.children().getLast());
        assertEquals(1, ((Element.Stack) cells.get(2)).children().size());
    }

    @Test
    void warningPartialValueAndUnseenHint() {
        String icon = "minecraft:ender_chest";
        var page = page(45);
        var card = StorageCard.build(id, icon, Optional.of(page), 10_800_100, 2, true,
                key -> key.equals("DIAMOND") ? OptionalDouble.of(5) : OptionalDouble.empty());
        assertEquals(Ui.card(Ui.header(icon, "Ender Chest 3", Ui.chip("3h ago", Tone.WARNING)),
                List.of(StorageCard.grid(page), Ui.row("Free", "43/45"), Ui.row("Without upgrades", "160+"))), card);
        assertEquals(Ui.card(Ui.header(icon, id.label(), Ui.chip("Just now", Tone.NEUTRAL)),
                List.of(StorageCard.grid(page), Ui.row("Free", "43/45"))),
                StorageCard.build(id, icon, Optional.of(page), 100, 24, false, key -> fail()));
        assertTrue(StorageCard.build(id, icon, Optional.empty(), 100, 24, true, key -> fail())
                .toString().contains("Not seen yet: open it once"));
    }
}
