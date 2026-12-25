package io.github.maltenn.skyblockultimate.core.price;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.price.BazaarBook.Level;
import io.github.maltenn.skyblockultimate.core.data.DataFetcher;
import io.github.maltenn.skyblockultimate.core.data.DataFormatException;
import io.github.maltenn.skyblockultimate.core.item.ItemCatalog;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PriceTablesTest {
    @Test void sidesOrderLimitsAndSingleDownload(@TempDir Path folder) throws Exception {
        byte[] json = """
                {"products":{"wheat":{
                  "sell_summary":[{"pricePerUnit":6,"amount":12,"orders":1},null,
                    {"pricePerUnit":3,"amount":0,"orders":1},{"pricePerUnit":2,"orders":1},
                    {"pricePerUnit":4,"amount":7,"orders":2},{"pricePerUnit":1e400,"amount":1,"orders":1}],
                  "buy_summary":[{"pricePerUnit":7,"amount":50,"orders":3},
                    {"amount":1,"pricePerUnit":8,"orders":1.5},%s{"amount":1,"pricePerUnit":90,"orders":1}],
                  "quick_status":{"sellMovingWeek":5000000000,"buyMovingWeek":345}},
                  "other":{"quick_status":{"sellPrice":9}}}}
                """.formatted("""
                    {"pricePerUnit":9,"amount":3,"orders":2},
                    """.repeat(31)).getBytes(StandardCharsets.UTF_8);
        assertArrayEquals(new double[]{7, 6}, PriceTables.bazaar(json).get("WHEAT"));
        var requests = new AtomicInteger();
        DataFetcher fetch = (uri, etag, limit) -> {
            requests.incrementAndGet();
            return new DataFetcher.Response(200, json, Optional.empty());
        };
        var service = new PriceService(fetch, Optional.empty(), folder, Runnable::run,
                Clock.fixed(Instant.EPOCH, ZoneOffset.UTC), () -> null, event -> {});
        service.tick(false);
        service.tick(false);
        assertEquals(0, requests.get());
        service.tick(true);
        service.tick(true);
        var book = service.bazaarBook("wheat").orElseThrow();
        assertEquals(Instant.EPOCH, book.fetched());
        assertEquals(List.of(new Level(6, 12, 1), new Level(4, 7, 2)), book.buyOrders());
        assertEquals(30, book.sellOffers().size());
        assertEquals(new Level(7, 50, 3), book.sellOffers().getFirst());
        assertEquals(9, book.sellOffers().get(1).pricePerUnit());
        assertEquals(5_000_000_000L, book.instantSellsWeek());
        assertEquals(345, book.instantBuysWeek());
        assertEquals(6, service.bazaarHistory("wheat", Duration.ofHours(6)).getFirst().sell());
        assertTrue(service.status().stream().anyMatch(line -> line.startsWith("Bazaar history: 2 products")));
        assertTrue(service.bazaarBook("other").isEmpty());
        assertEquals(1, requests.get());
        assertThrows(UnsupportedOperationException.class, book.buyOrders()::clear);
        assertThrows(IllegalArgumentException.class, () -> new Level(Double.NaN, 1, 2));
        assertThrows(IllegalArgumentException.class, () -> new Level(1, 1, 0));
    }

    /** Hypixel keeps old products such as Amalgamated Crimsonite in the list, which then sell in the Auction House. */
    @Test void anOldProductNobodyTradesHasNoPrice() throws Exception {
        var prices = PriceTables.bazaar("""
                {"products":{
                  "AMALGAMATED_CRIMSONITE":{"sell_summary":[],"buy_summary":[],
                    "quick_status":{"sellPrice":0.0,"buyPrice":0.0,"sellVolume":0,"buyVolume":0}},
                  "SOLAR_PANEL":{"sell_summary":[{"pricePerUnit":5,"amount":1,"orders":1}],"buy_summary":[],
                    "quick_status":{"sellPrice":5.0,"buyPrice":0.0}}}}
                """.getBytes(StandardCharsets.UTF_8));
        assertEquals(java.util.Set.of("SOLAR_PANEL"), prices.keySet());
    }

    /** Hypixel's answer says at its end what it was: the rows before it do not count then. */
    @Test
    void refusesAFailedAnswerThatSaysSoLast() {
        String products = "{\"products\":{\"INK_SACK:3\":{\"buy_summary\":[{\"pricePerUnit\":2,\"amount\":1,\"orders\":1}]}}";
        assertThrows(DataFormatException.class, () -> PriceTables.bazaar((products + ",\"success\":false}").getBytes(StandardCharsets.UTF_8)));
        assertThrows(DataFormatException.class, () -> PriceTables.bazaar("{\"products\":[1]}".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void tablesShareTheNamesOfItems() throws DataFormatException {
        byte[] bazaar = "{\"products\":{\"wheat\":{\"buy_summary\":[{\"pricePerUnit\":2}]}}}".getBytes(StandardCharsets.UTF_8);
        String bin = PriceTables.lowestBin("{\"Wheat\":5}".getBytes(StandardCharsets.UTF_8)).keySet().iterator().next();
        assertSame(bin, PriceTables.bazaar(bazaar).keySet().iterator().next());
        assertSame(bin, ItemCatalog.parse("{\"items\":[{\"id\":\"WHEAT\",\"material\":\"WHEAT\",\"name\":\"Wheat\"}]}"
                .getBytes(StandardCharsets.UTF_8)).names().keySet().iterator().next());
    }
}
