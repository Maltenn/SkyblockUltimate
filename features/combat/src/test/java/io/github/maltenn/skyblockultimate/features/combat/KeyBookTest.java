package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.KeyFaction.*;
import static io.github.maltenn.skyblockultimate.features.combat.KeyTier.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.*;
import org.junit.jupiter.api.Test;

class KeyBookTest {
    private final KeyBook book = new KeyBook();
    private final FixedPrices prices = new FixedPrices().bazaar(MAGE.id, 100, 10).lowestBin(STAR, 50);
    private final SackStock sacks = new SackStock(List.of(
            new SackStock.Entry(MAGE.material, Optional.of(MAGE.id), 5, false, 100)));

    private KeyBook.Resources stock(long material, long stars, Long coins, boolean count) {
        return new KeyBook.Resources(Map.of(MAGE.id, material, STAR, stars, HOT.id, 2L), sacks, count, coins, prices);
    }

    @Test
    void prioritiesPersistenceAndOfferChanges() {
        var r = stock(0, 0, null, false);
        assertNull(book.faction());
        assertNull(book.plan(BASIC, r).keyCost());
        book.widget(MAGE, 0L);
        assertEquals(0L, book.reputation());
        assertFalse(book.plan(BASIC, r).offer().materialsRead());
        var shop = new KeyShop.Reading(BARBARIAN, Map.of(BASIC, new KeyShop.Offer(123, 6, 3, true)));
        assertEquals(-1L, book.learn(shop).get(BASIC));
        assertTrue(book.learn(shop).isEmpty());
        book.widget(MAGE, 999L);
        assertEquals(BARBARIAN, book.faction());
        assertTrue(book.plan(BASIC, r).offer().materialsRead());
        book.lastRun = FIERY;
        var copy = KeyBook.decode(book.encode());
        assertEquals(book.encode(), copy.encode());
        assertEquals(KeyBook.Source.SAVED, copy.source());
        assertEquals(123, copy.plan(BASIC, r).offer().coins());
        copy.widget(MAGE, null);
        assertEquals(999L, copy.reputation());
        assertEquals(200000, copy.plan(BASIC, r).offer().coins());
        book.learn(null);
        assertEquals(MAGE, book.faction());
        for (String bad : List.of("garbage", "v1", "v1\nMAGE\nHOT\nabc", copy.encode() + "\nmore"))
            assertNull(KeyBook.decode(bad).faction());
    }

    @Test
    void gatesAndTargets() {
        var r = stock(100, 10, 10_000_000L, false);
        assertNull(book.plan(HOT, r).repShort());
        assertEquals(BASIC, book.target("auto"));
        book.widget(MAGE, null);
        assertEquals(1, KeyBook.best(List.of(book.plan(BASIC, r), book.plan(HOT, r))));
        for (var entry : Map.of(999L, BASIC, 1000L, HOT, 2999L, HOT, 12000L, INFERNAL).entrySet()) {
            book.widget(MAGE, entry.getKey());
            assertEquals(entry.getValue(), book.target("auto"));
            assertEquals(entry.getValue().number, KeyBook.best(Arrays.stream(KeyTier.values())
                    .map(t -> book.plan(t, r)).toList()));
        }
        book.widget(MAGE, 0L);
        assertEquals(1000L, book.plan(HOT, r).repShort());
        book.widget(BARBARIAN, 7000L);
        book.widget(MAGE, 0L);
        assertEquals(FIERY, book.target("auto"));
        assertEquals(5000L, book.plan(INFERNAL, r).repShort());
        book.lastRun = HOT;
        assertEquals(HOT, book.target("auto"));
        assertEquals(BURNING, book.target("burning"));
    }

    @Test
    void stockBoundsAndValuation() {
        book.widget(MAGE, 1000L);
        var p = book.plan(HOT, stock(3, 8, 2_000_000L, true));
        assertEquals(2, p.held());
        assertEquals(2, p.affordable());
        assertEquals("~8", p.material().mark());
        assertTrue(p.stars().sacksUnknown());
        assertEquals(1, book.plan(HOT, stock(12, 2, 2_000_000L, false)).affordable());
        assertEquals(1, book.plan(HOT, stock(12, 8, 400_000L, false)).affordable());
        var unknown = book.plan(HOT, stock(12, 8, null, false));
        assertNull(unknown.missingCoins());
        assertEquals(0, unknown.affordable());
        var r = stock(3, 0, 280_000L, false);
        p = book.plan(HOT, r);
        assertEquals(0, p.affordable());
        assertFalse(p.material().sacksUnknown());
        assertEquals(120000, p.missingCoins());
        assertEquals(1, p.missingMaterial());
        assertEquals(2, p.missingStars());
        assertEquals(200d, p.buyCost());
        assertEquals(400500d, p.keyCost());
        book.widget(BARBARIAN, null);
        assertNull(book.plan(HOT, r).buyCost());
        assertNull(book.plan(HOT, r).keyCost());
        book.widget(MAGE, null);
        prices.valuation(Valuation.NPC);
        assertNull(book.plan(HOT, r).buyCost());
        assertNull(book.plan(HOT, r).keyCost());
    }
}
