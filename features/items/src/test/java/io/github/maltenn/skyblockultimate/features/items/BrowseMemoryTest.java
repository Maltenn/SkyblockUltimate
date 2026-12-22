package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.BrowseMemory.*;

class BrowseMemoryTest {
    private long now;
    private final BrowseMemory memory = new BrowseMemory(() -> Instant.ofEpochSecond(now));

    static Entry entry(int page, String name, int price, boolean bid, String seller, int seconds) {
        var item = ItemReader.read(ItemReader.parseJson("{\"id\":\"A\"}"), name,
                List.of((bid ? "Top bid: " : "Buy it now: ") + price + " coins", "Seller: " + seller,
                        "Ends in: " + seconds + "s"), 1).orElseThrow();
        return Entry.read(AuctionListing.read(17, item).orElseThrow(), page, 0);
    }

    private void add(int page, String name, String sort) {
        memory.remember(BrowseStateTest.state(page, sort),
                List.of(entry(page, name, 100, false, "[VIP] Alex", 30)), 2);
    }

    @Test
    void dedupeExpiryCapAndKey() {
        add(1, "One", "Random");
        add(2, "One", "Random");
        assertEquals(1, memory.listings().size());
        assertEquals(2, memory.listings().getFirst().page());
        add(3, "Three", "Random");
        add(4, "Four", "Random");
        assertEquals(List.of(3, 4), memory.listings().stream().map(Entry::page).toList());
        add(5, "Five", "Lowest Price");
        assertEquals(1, memory.pages());
        now = 30;
        assertTrue(memory.listings().isEmpty());
    }

    @Test
    void uuidFollowsChangingBidAndNeverRestoresOldDeadline() {
        for (int page = 1; page <= 2; page++) {
            var item = ItemReader.read(ItemReader.parseJson("{\"id\":\"A\",\"uuid\":\"same\"}"), "Sword",
                    List.of("Top bid: " + page * 500 + " coins", "Ends in: " + (page == 1 ? 90 : 10) + "s"),
                    1).orElseThrow();
            var entry = Entry.read(AuctionListing.read(17, item).orElseThrow(), page, 0);
            memory.remember(BrowseStateTest.state(page, "Random"), List.of(entry), 2);
            assertEquals(page == 1, memory.first(entry));
        }
        assertEquals(1, memory.listings().size());
        assertEquals(1000, memory.listings().getFirst().listing().price());
        now = 11;
        assertTrue(memory.listings().isEmpty());
        add(2, "Other", "Random");
        assertEquals(1, memory.listings().size());
    }

    @Test
    void fourOrders() {
        var a = new Rated(entry(1, "A", 100, false, "One", 90), verdict(-50), 200);
        var b = new Rated(entry(2, "B", 900, false, "Two", 30), verdict(-25), 1200);
        var c = new Rated(entry(3, "C", 50, false, "Three", 60), verdict(0), 50);
        var list = List.of(a, b, c);
        assertEquals(list, list.stream().sorted(Rated.order("deal")).toList());
        assertEquals(List.of(c, a, b), list.stream().sorted(Rated.order("price")).toList());
        assertEquals(List.of(b, c, a), list.stream().sorted(Rated.order("ending")).toList());
        assertEquals(List.of(b, a, c), list.stream().sorted(Rated.order("gap")).toList());
    }

    private FairPrice.Verdict verdict(long percent) {
        return new FairPrice.Verdict(FairPrice.Level.FAIR, percent, 100, "3d", false, "");
    }
}
