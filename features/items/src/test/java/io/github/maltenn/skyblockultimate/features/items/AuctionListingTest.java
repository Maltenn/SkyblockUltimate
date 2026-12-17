package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AuctionListingTest {
    private Optional<AuctionListing> read(String... lines) {
        var item = ItemReader.read(ItemReader.parseJson("{\"id\":\"A\"}"), "A", List.of(lines), 16).orElseThrow();
        return AuctionListing.read(29, item);
    }

    @Test
    void wholeStackAndCurrentBid() {
        var bin = read("Stats", "Buy it now: 50,000,000,000 coins").orElseThrow();
        assertEquals(AuctionListing.Kind.BIN, bin.kind());
        assertEquals(16, bin.item().count());
        assertEquals(50_000_000_000L, bin.price());
        assertEquals(29, bin.slot());
        assertEquals(AuctionListing.Kind.BID, read("Starting bid: 5 coins").orElseThrow().kind());
        assertEquals(1200, read("Starting bid: 5 coins", "Top bid: 1,200 coins").orElseThrow().price());
    }

    @Test
    void malformed() {
        assertTrue(read().isEmpty());
        for (String amount : List.of("0", "12,34", "50,000,000,001", "999999999999999999999", "-7", "5.0")) {
            assertTrue(read("Buy it now: " + amount + " coins").isEmpty());
            assertTrue(read("Top bid: " + amount + " coins").isEmpty());
        }
    }
}
