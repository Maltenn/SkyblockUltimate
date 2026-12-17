package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.lang.reflect.Proxy;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.items.AuctionListing.Kind.*;
import static io.github.maltenn.skyblockultimate.features.items.FairPrice.*;
import static io.github.maltenn.skyblockultimate.features.items.FairPrice.Level.*;
import static org.junit.jupiter.api.Assertions.*;

class FairPriceTest {
    private final FixedPrices prices = new FixedPrices().averageBin("A", 75, 100).lowestBin("A", 80);
    private final Options options = new Options(15, 25, true, false, 2, false);

    private AuctionListing listing(String extra, int count, long price, AuctionListing.Kind kind) {
        var item = ItemReader.read(ItemReader.parseJson("{\"id\":\"A\"" + extra + "}"), "A", List.of(), count);
        return new AuctionListing(1, item.orElseThrow(), price, kind);
    }

    private Verdict at(long price) {
        return judge(listing("", 2, price, BIN), prices, OptionalDouble.empty(), options, Instant.EPOCH);
    }

    @Test
    void thresholdsUseStackAndUnroundedDifferences() {
        assertEquals("3d", at(200).basis());
        assertEquals(-30, at(140).percent());
        assertEquals(STEAL, at(140).level());
        assertEquals(CHEAP, at(141).level());
        assertEquals(CHEAP, at(170).level());
        assertEquals(FAIR, at(171).level());
        assertEquals(FAIR, at(249).level());
        assertEquals(OVER, at(250).level());
        assertEquals(OVER, at(299).level());
        assertEquals(FAR_OVER, at(300).level());
        assertFalse(at(300).uncertain());
        prices.lowestBin("A", 150);
        assertEquals(FAIR, at(300).level());
        assertEquals(25, at(375).percent());
        assertEquals("lowest", at(375).basis());
    }

    @Test
    void fallbacksAndFloor() {
        prices.averageBin("A", 90, 0);
        assertEquals("1d", at(180).basis());
        prices.averageBin("A", 0, 0);
        assertEquals("lowest", at(160).basis());
        assertTrue(at(160).uncertain());
        assertEquals(FAIR, at(160).level());
        prices.npc("A", 81);
        assertEquals(CHEAP, at(160).level());
        assertEquals("npc", at(160).basis());
        prices.lowestBin("A", 0);
        assertEquals(162, at(160).reference());
        prices.npc("A", 0);
        assertEquals(UNKNOWN, at(160).level());
    }

    @Test
    void upgradesAndCautions() {
        var upgraded = listing(",\"hot_potato_count\":1", 2, 300, BIN);
        assertEquals(FAIR, judge(upgraded, prices, OptionalDouble.of(160), options, Instant.EPOCH).level());
        assertTrue(judge(listing("", 1, 200, BID), prices, OptionalDouble.empty(), options, Instant.EPOCH)
                .reason().contains("bid can rise"));
        var pet = listing(",\"petInfo\":{\"type\":\"BEE\",\"tier\":\"COMMON\"}", 1, 200, BIN);
        prices.averageBin(prices.priceKey(pet.item()), 100, 100);
        assertTrue(judge(pet, prices, OptionalDouble.empty(), options, Instant.EPOCH).reason().contains("pet level"));
    }

    @Test
    void freshnessBoundary() {
        Prices timed = (Prices) Proxy.newProxyInstance(Prices.class.getClassLoader(), new Class<?>[]{Prices.class},
                (proxy, method, args) -> method.getName().equals("lowestBinUpdated")
                        ? Optional.of(Instant.EPOCH) : method.invoke(prices, args));
        var listing = listing("", 1, 170, BIN);
        assertEquals(FAR_OVER, judge(listing, timed, OptionalDouble.empty(), options, Instant.ofEpochSecond(7200)).level());
        var stale = judge(listing, timed, OptionalDouble.empty(), options, Instant.ofEpochSecond(10800));
        assertEquals(UNKNOWN, stale.level());
        assertEquals("prices 3h old", stale.reason());
    }
}
