package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.DarkAuctionBook.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class DarkAuctionBookTest {
    private final DarkAuctionBook book = new DarkAuctionBook();
    private final History history = new History();

    @Test
    void announcementsAndDoubledResults() {
        book.announce(true, "A", null, 30, null);
        assertFalse(book.sidebar("B", null, null));
        assertEquals(30L, book.current().start());
        assertEquals("A", book.close(50, 0).item());
        assertNull(book.close(50, 1));
        assertEquals("A", book.chatItem());
        book.announce(false, "B", null, 40, null);
        assertEquals(0, book.close(0, 2).bid());
        assertNull(book.close(0, 3));
        assertEquals(2, book.results().size());
        book.announce(true, "C", null, 50, null);
        assertTrue(book.results().isEmpty());
    }

    @Test
    void unknownAndStaleSidebar() {
        Result unknown = book.close(20, 0);
        assertEquals("Unknown item", unknown.display());
        history.record(unknown);
        assertTrue(history.rows.isEmpty());
        assertTrue(book.sidebar("A", null, null));
        assertNull(book.current().start());
        book.close(50, 1);
        assertFalse(book.sidebar("A", null, null));
        assertTrue(book.sidebar("B", null, null));
        book.announce(false, "C", null, 60, null);
        assertEquals("C", book.close(70, 2).item());
        assertFalse(book.sidebar("C", null, null));
        assertFalse(book.sidebar(null, null, null));
        assertTrue(book.sidebar("C", null, null));
    }

    private void add(String item, long amount) {
        history.record(new Result(item, amount, amount + 1, false));
    }

    @Test
    void medianAndUnsold() {
        add("A", 50);
        add("A", 10);
        add("A", 0);
        assertNull(history.usual("A"));
        add("A", 30);
        assertEquals(30L, history.usual("A"));
        add("A", 40);
        assertEquals(35L, history.usual("A"));
        assertEquals(1, history.rows.get("A").unsold());
    }

    @Test
    void boundedByRecency() {
        for (int i = 1; i <= 60; i++) add("item" + i, i);
        for (int i = 1; i <= 21; i++) add("item1", i);
        add("new", 22);
        assertEquals(60, history.rows.size());
        assertFalse(history.rows.containsKey("item2"));
        assertEquals(20, history.rows.get("item1").bids().size());
        assertEquals(new Bid(3, 2), history.rows.get("item1").bids().getFirst());
    }

    private void sold(Long purse) {
        book.announce(true, "Artifact", "KEY", 10, purse);
        book.close(50, 100);
    }

    @Test
    void itemByNameOrKeyAndOnlyOnce() {
        sold(null);
        assertNull(book.purse(50, 101));
        assertTrue(book.gained("Artifact", "", 101).mine());
        sold(100L);
        assertTrue(book.gained("Other", "KEY", 101).mine());
        assertNull(book.purse(50, 102));
    }

    @Test
    void purseMayLag() {
        sold(100L);
        assertNull(book.purse(100, 100));
        assertNull(book.purse(51, 101));
        assertTrue(book.purse(50, 10100).mine());
        assertNull(book.gained("Artifact", "KEY", 10100));
    }

    @Test
    void refundedUnrelatedAndLateSignals() {
        sold(100L);
        assertNull(book.purse(100, 100));
        assertNull(book.gained("Other", "", 200));
        assertNull(book.purse(50, 10101));
        assertNull(book.gained("Artifact", "KEY", 10101));
        assertFalse(book.last().mine());
    }

    @Test
    void damagedRowAndVersion() {
        add("Sirius'\tPhone", 20);
        add("A", 0);
        String label = DarkAuctionCodec.encode(history);
        assertEquals(history.rows, DarkAuctionCodec.decode(label).rows);
        assertEquals(history.rows, DarkAuctionCodec.decode(label.replace("\nA", "\nbad\t0\t1\t7\nA")).rows);
        assertTrue(DarkAuctionCodec.decode("da2" + label.substring(3)).rows.isEmpty());
    }
}
