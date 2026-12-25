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

    private static byte[] bytes(String json) {
        return json.replace('\'', '"').getBytes(StandardCharsets.UTF_8);
    }

    @Test void anAnswerThatIsNoPriceListIsAFault() {
        for (String bad : List.of("", "null", "[]", "{", "<html>", "{}", "{'success':false,'products':{}}", "{'products':[]}",
                "{'products':{}}", "{'products':{'A':5,'B':null,'C':{},'D':{'quick_status':[]}}}",
                "{'products':{'A':{'sell_summary':{},'buy_summary':[5],'quick_status':{'buyPrice':'7','sellPrice':-1}}}}",
                "{'products':{'A':{'quick_status':{'buyPrice':1e14}}}}")) {
            assertThrows(DataFormatException.class, () -> PriceTables.bazaar(bytes(bad)), bad);
        }
        for (String bad : List.of("", "[]", "{}", "{'A':'5','B':0,'C':-1,'D':1e400,'E':{},'F':null}", "{'updated':5}",
                "{'prices':[]}", "{'prices':{}}")) {
            assertThrows(DataFormatException.class, () -> PriceTables.lowestBin(bytes(bad)), bad);
        }
        for (String bad : List.of("{'prices':{'A':5}}", "{'listings':{}}", "{'prices':{'A':5},'listings':[]}")) {
            assertThrows(DataFormatException.class, () -> PriceTables.cleanBin(bytes(bad)), bad);
        }
        assertThrows(DataFormatException.class, () -> PriceTables.averages(bytes("{'day':[]}")));
    }

    @Test void onePriceThatIsDamagedCostsOnlyItself() throws Exception {
        assertEquals(java.util.Map.of("A;4", 5.0), PriceTables.lowestBin(bytes("{'updated':1,'prices':{'a;4':5,'B':'x','C':null}}")));
        var clean = PriceTables.cleanBin(bytes("{'prices':{'A':5,'B':6,'C':7},'listings':{'A':2,'B':0,'C':1e300}}"));
        assertEquals(java.util.Map.of("A", new io.github.maltenn.skyblockultimate.api.price.Prices.CleanBin(5, 2)), clean);
        var averages = PriceTables.averages(bytes("{'day':{'A':5,'B':'x'},'three_days':{'C':7}}"));
        assertEquals(java.util.Set.of("A", "C"), averages.keySet());
        assertTrue(Double.isNaN(averages.get("A")[1]));
        assertTrue(Double.isNaN(averages.get("C")[0]));
    }

    @Test void aStampThatIsNoneIsLeftOut() throws Exception {
        for (String bad : List.of("0", "-5", "'x'", "null", "{}")) {
            assertEquals(Optional.empty(), PriceTables.published(bytes("{'updated':" + bad + "}")), bad);
        }
        assertEquals(Optional.empty(), PriceTables.published(bytes("[")));
        assertEquals(Optional.of(Instant.ofEpochMilli(5)), PriceTables.published(bytes("{'updated':5}")));
        String one = "{'products':{'A':{'quick_status':{'buyPrice':7}}},'lastUpdated':";
        assertTrue(PriceTables.bazaarTable(bytes(one + "1000}")).updated().isEmpty());
        assertTrue(PriceTables.bazaarTable(bytes(one + "'x'}")).updated().isEmpty());
        assertEquals(Optional.of(Instant.ofEpochMilli(1_765_700_000_000L)),
                PriceTables.bazaarTable(bytes(one + "1765700000000}")).updated());
    }
}
