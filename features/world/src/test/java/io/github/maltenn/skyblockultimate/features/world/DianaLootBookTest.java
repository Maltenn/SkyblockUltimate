package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaDrops.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import org.junit.jupiter.api.Test;

class DianaLootBookTest {
    private final FixedPrices prices = new FixedPrices().lowestBin(CLAW, 2).npc(CLAW, 1).lowestBin(ENCHANTED, 400);
    private final DianaLootBook book = new DianaLootBook();

    @Test
    void pricesAndCompaction() {
        book.add(CLAW, 161, false);
        book.coins(10, false);
        book.coins(90, true);
        assertEquals(332, book.summary(prices::worthOf, false).profit());
        assertEquals(0, book.summary(prices::worthOf, false).rate());
        book.compact(4);
        book.burrows = 3;
        book.millis = 1800000;
        var copy = DianaLootBook.decode(book.encode());
        assertEquals(book.encode(), copy.encode());
        var result = copy.summary(prices::worthOf, true);
        assertEquals(502, result.profit());
        assertEquals(1004, result.rate());
        assertEquals(167, result.each());
        prices.valuation(Valuation.NPC);
        assertEquals(11, copy.summary(prices::worthOf, false).profit());
        assertEquals(1, copy.summary(prices::worthOf, false).unknown());
        assertEquals("v1,0,0,0,0", DianaLootBook.decode("v1,1,x,3,4").encode());
    }

    @Test
    void electionBoundary() {
        long election = (SkyblockCalendar.EPOCH_SECOND + 88 * SkyblockCalendar.DAY_SECONDS) * 1000;
        assertEquals("t0.", StreakBook.term(election - 1));
        assertEquals("t1.", StreakBook.term(election));
    }

    @Test
    void namesAndBooks() {
        var drops = new DianaDrops("new_item, TEST_EXTRA");
        for (String id : drops.ids) {
            String name = title(id);
            assertEquals(id, drops.resolve(prices, name, ""));
            prices.name(id, name);
            assertEquals(id, prices.idForName(name).orElseThrow());
            assertEquals(id, drops.resolve(prices, name, ""));
        }
        assertEquals(CHIMERA, drops.resolve(prices, "Enchanted Book (Chimera I)", "ENCHANTED_BOOK"));
        assertEquals(LOOTING, drops.resolve(prices, "Enchanted Book (Looting VII)", ""));
        assertEquals("", drops.resolve(prices, "Enchanted Book (Looting VI)", ""));
    }
}
