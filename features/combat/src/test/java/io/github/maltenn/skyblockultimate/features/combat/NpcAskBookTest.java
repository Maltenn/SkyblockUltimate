package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.NpcAsk.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemLost;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class NpcAskBookTest {
    private final NpcAskBook book = new NpcAskBook();
    private final FixedPrices prices = new FixedPrices();
    private final InventorySnapshot empty = new InventorySnapshot(Map.of());

    static SkyblockItem stack(String id, String name, int count) {
        return new SkyblockItem(id, Optional.empty(), name, List.of(), count, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    @Test
    void factionsAndFixedItems() {
        for (String faction : List.of("", "mage", "barbarian")) {
            book.faction(faction);
            var saved = NpcAskBook.decode(book.encode());
            for (var who : NpcAsk.values()) {
                assertEquals(who == PABLO, saved.accepts(who, false));
                assertEquals(who == PABLO || faction.isEmpty() || (who == SIRIH) == faction.equals("barbarian"),
                        saved.accepts(who, true));
            }
        }
        book.ask(SIRIH, "", 1);
        book.ask(AVORIUS, "", 1);
        var rows = book.status(empty, Optional.empty(), prices, true);
        assertEquals("CUP_OF_BLOOD", rows.getFirst().ask().itemId().orElseThrow());
        assertEquals("SULPHUR_ORE", rows.getLast().ask().itemId().orElseThrow());
    }

    @Test
    void exactNameThenIdAndNetLoss() {
        book.ask(PABLO, " Rose ", 1);
        var inventory = new InventorySnapshot(Map.of(0, stack("A", "rose", 2), 1, stack("B", "Red Rose", 4)));
        assertEquals(2, book.status(inventory, Optional.empty(), prices, true).getFirst().held());
        assertFalse(book.resolve(prices));
        assertTrue(book.given(new ItemLost("A", "", "Red Rose", 1)).isEmpty());
        assertEquals(1, book.given(new ItemLost("A", "", "ROSE", 1)).size());
        book.ask(PABLO, "Rose", 2);
        assertTrue(book.resolve(prices.name("B", "Rose")));
        assertEquals(4, book.status(inventory, Optional.empty(), prices, true).getFirst().held());
        assertTrue(book.given(new ItemLost("A", "", "Rose", 1)).isEmpty());
        assertEquals(1, book.given(new ItemLost("B", "", "Other", 1)).size());
    }

    @Test
    void stockAndPricePriority() {
        book.ask(PABLO, "Rose", 1);
        var stock = Optional.of(new SackStock(List.of(new SackStock.Entry("rose", Optional.empty(), 3, false, 0))));
        var row = book.status(empty, stock, prices, true).getFirst();
        assertEquals("in_sacks", row.phase());
        assertTrue(NpcAskCard.line(row).contains("~3 in sacks"));
        prices.lowestBin("R", 50);
        assertTrue(book.status(empty, Optional.empty(), prices, true).getFirst().cost().isEmpty());
        book.resolve(prices.name("R", "Rose"));
        assertEquals(50, book.status(empty, Optional.empty(), prices, true).getFirst().cost().orElseThrow());
        prices.bazaar("R", 20, 10);
        for (var absent : List.of(Optional.<SackStock>empty(), Optional.of(new SackStock(List.of())))) {
            row = book.status(empty, absent, prices, true).getFirst();
            assertEquals("missing", row.phase());
            assertTrue(row.sacks().isEmpty());
            assertEquals(20, row.cost().orElseThrow());
        }
        var zero = Optional.of(new SackStock(List.of(new SackStock.Entry("Other", Optional.of("R"), 0, true, 0))));
        assertEquals("missing", book.status(empty, zero, prices, true).getFirst().phase());
        assertTrue(book.status(empty, zero, prices, false).getFirst().cost().isEmpty());
        assertTrue(book.status(empty, stock, prices, true).getFirst().cost().isEmpty());
        var inventory = new InventorySnapshot(Map.of(0, stack("R", "", 1), 1, stack("R", "", 4)));
        row = book.status(inventory, stock, prices, true).getFirst();
        assertEquals("ready", row.phase());
        assertEquals(5, row.held());
        assertTrue(row.cost().isEmpty());
        prices.valuation(Valuation.NPC);
        assertTrue(book.status(empty, zero, prices, true).getFirst().cost().isEmpty());
        assertTrue(book.status(empty, zero, new FixedPrices(), true).getFirst().cost().isEmpty());
    }

    @Test
    void replacementPersistenceAndExpiry() {
        book.ask(SIRIH, "", 0);
        assertTrue(book.ask(PABLO, "Rose", 1));
        assertFalse(book.ask(PABLO, "rose", 2));
        assertEquals(1, book.status(empty, Optional.empty(), prices, false).getFirst().ask().askedMillis());
        assertTrue(book.ask(PABLO, "Daisy", 3));
        var copy = NpcAskBook.decode(book.encode());
        assertEquals(book.encode(), copy.encode());
        assertFalse(copy.expire(3_600_000, 1));
        assertTrue(copy.expire(3_600_003, 1));
        assertFalse(copy.empty());
        assertTrue(copy.expire(3_600_004, 1));
        assertTrue(copy.empty());
        for (String bad : List.of("", "garbage", "mage\nPABLO", "\nINVALID\nA\nB\n1", book.encode() + "bad")) {
            assertEquals("", NpcAskBook.decode(bad).encode());
        }
    }
}
