package io.github.maltenn.skyblockultimate.core.price;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.PetInfo;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.core.data.DataFetcher;
import io.github.maltenn.skyblockultimate.core.data.DataFormatException;
import io.github.maltenn.skyblockultimate.core.item.ItemCatalog;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PriceServiceTest {
    @TempDir
    Path folder;

    private static final String BAZAAR = """
            {"success":true,"lastUpdated":1,"products":{
              "ENCHANTED_DIAMOND":{"product_id":"ENCHANTED_DIAMOND","quick_status":{"buyPrice":171,"sellPrice":159},
                "buy_summary":[{"amount":10,"pricePerUnit":170.5,"orders":1}],
                "sell_summary":[{"amount":64,"pricePerUnit":160.2,"orders":2},{"amount":5,"pricePerUnit":150,"orders":1}]},
              "ENCHANTMENT_ULTIMATE_WISE_5":{"quick_status":{"buyPrice":2000000,"sellPrice":0}},
              "BROKEN":{"quick_status":"x"}}}
            """;
    private static final String LOWEST_BIN = "{\"updated\":1,\"prices\":{\"HYPERION\":9.5E8,\"ENDER_DRAGON;4\":6.0E8}}";
    private static final String ITEMS = """
            {"success":true,"items":[{"id":"ENCHANTED_DIAMOND","material":"DIAMOND","name":"Enchanted Diamond",
              "npc_sell_price":128}]}
            """;

    static SkyblockItem item(String id, Map<String, Integer> enchantments, Optional<PetInfo> pet,
                             Map<String, Object> attributes, int count) {
        return new SkyblockItem(id, Optional.empty(), id, List.of(), count, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, enchantments, Map.of(), List.of(), pet, attributes);
    }

    @Test
    void cleanBinNeedsPriceAndListings() throws DataFormatException {
        var table = PriceTables.cleanBin(("{\"updated\":1,\"prices\":{\"hyperion\":5.1E8,\"LONELY\":3},"
                + "\"listings\":{\"HYPERION\":14}}").getBytes(StandardCharsets.UTF_8));
        assertEquals(Map.of("HYPERION", new io.github.maltenn.skyblockultimate.api.price.Prices.CleanBin(5.1e8, 14)), table);
        org.junit.jupiter.api.Assertions.assertThrows(DataFormatException.class,
                () -> PriceTables.cleanBin(LOWEST_BIN.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void readsWhenTheFileWasMade() {
        assertEquals(Optional.of(Instant.ofEpochMilli(1)), PriceTables.published(LOWEST_BIN.getBytes(StandardCharsets.UTF_8)));
        for (String none : List.of("{\"HYPERION\":1}", "{\"updated\":\"soon\"}", "[]", "x")) {
            assertEquals(Optional.empty(), PriceTables.published(none.getBytes(StandardCharsets.UTF_8)), none);
        }
    }

    @Test
    void tablesParse() throws DataFormatException {
        Map<String, double[]> bazaar = PriceTables.bazaar(BAZAAR.getBytes(StandardCharsets.UTF_8));
        assertEquals(2, bazaar.size());
        assertEquals(160.2, bazaar.get("ENCHANTED_DIAMOND")[1]);
        assertEquals(Map.of("HYPERION", 9.5e8, "ENDER_DRAGON;4", 6.0e8),
                PriceTables.lowestBin(LOWEST_BIN.getBytes(StandardCharsets.UTF_8)));
        Map<String, double[]> averages = PriceTables.averages(
                "{\"updated\":1,\"day\":{\"a\":5},\"three_days\":{\"A\":4,\"B\":3}}".getBytes(StandardCharsets.UTF_8));
        assertEquals(5.0, averages.get("A")[0]);
        assertEquals(4.0, averages.get("A")[1]);
        assertTrue(Double.isNaN(averages.get("B")[0]));
        assertEquals(Map.of("A", 1.0), PriceTables.lowestBin("{\"A\":1,\"B\":0,\"C\":\"x\"}".getBytes(StandardCharsets.UTF_8)));
        assertThrows(DataFormatException.class, () -> PriceTables.bazaar("{\"success\":false}".getBytes(StandardCharsets.UTF_8)));
        assertThrows(DataFormatException.class, () -> PriceTables.lowestBin("[]".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void priceKeys() {
        assertEquals("HYPERION", PriceService.key(item("HYPERION", Map.of(), Optional.empty(), Map.of(), 1)));
        assertEquals("ENCHANTMENT_ULTIMATE_WISE_5",
                PriceService.key(item("ENCHANTED_BOOK", Map.of("ultimate_wise", 5), Optional.empty(), Map.of(), 1)));
        assertEquals("ENCHANTED_BOOK", PriceService.key(item("ENCHANTED_BOOK", Map.of("a", 1, "b", 2),
                Optional.empty(), Map.of(), 1)));
        PetInfo dragon = new PetInfo("ENDER_DRAGON", Rarity.LEGENDARY, OptionalInt.empty(), 0, Optional.empty(),
                Optional.empty());
        assertEquals("ENDER_DRAGON;4", PriceService.key(item("PET", Map.of(), Optional.of(dragon), Map.of(), 1)));
        assertEquals("MUSIC_RUNE;3", PriceService.key(item("RUNE", Map.of(), Optional.empty(),
                Map.of("runes", Map.of("MUSIC", 3.0)), 1)));
        assertEquals("POTION_CRITICAL;4", PriceService.key(item("POTION", Map.of(), Optional.empty(),
                Map.of("potion", "critical", "potion_level", 4.0), 1)));
    }

    private static SkyblockItem shard(String name) {
        return new SkyblockItem("ATTRIBUTE_SHARD", Optional.empty(), name, List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    @Test
    void aShardIsPricedByItsName() {
        assertEquals("SHARD_NESSIE", PriceService.key(shard("Nessie Shard")));
        assertEquals("SHARD_NESSIE", PriceService.key(shard("SELL Nessie Shard")));
        assertEquals("SHARD_CINDER_BAT", PriceService.key(shard("§9Cinderbat Shard x2")));
        assertEquals("ATTRIBUTE_SHARD", PriceService.key(shard("Attribute Shard")));
        assertEquals("ATTRIBUTE_SHARD", PriceService.key(shard("Fig Sharpening")));
    }

    @Test
    void namesOutsideTheItemListNeedAProduct() throws DataFormatException {
        String products = BAZAAR.replace("\"BROKEN\"", "\"SHARD_CINDER_BAT\":{\"quick_status\":{\"buyPrice\":9,"
                + "\"sellPrice\":7}},\"ENCHANTMENT_TURBO_CANE_4\":{\"quick_status\":{\"buyPrice\":5,\"sellPrice\":4}},"
                + "\"BROKEN\"");
        var catalog = ItemCatalog.parse(ITEMS.getBytes(StandardCharsets.UTF_8));
        var prices = new PriceService((uri, etag, max) ->
                new DataFetcher.Response(200, products.getBytes(StandardCharsets.UTF_8), Optional.empty()),
                Optional.empty(), folder, Runnable::run, Clock.systemUTC(), () -> catalog, event -> {});
        prices.tick(true);
        prices.tick(true);
        assertEquals(Optional.of("ENCHANTED_DIAMOND"), prices.idForName("Enchanted Diamond"));
        assertEquals(Optional.of("SHARD_CINDER_BAT"), prices.idForName("Cinderbat Shard"));
        assertEquals(Optional.of("ENCHANTMENT_TURBO_CANE_4"), prices.idForName("Turbo-Cane IV"));
        assertEquals(Optional.of("ENCHANTMENT_ULTIMATE_WISE_5"), prices.idForName("Ultimate Wise V"));
        assertEquals(Optional.of("ENCHANTMENT_ULTIMATE_WISE_5"), prices.idForName("§d§lWise V"));
        for (String none : List.of("Nessie Shard", "Attribute Shard", "Wise IV", "Coal Minion IV", "V", "")) {
            assertEquals(Optional.empty(), prices.idForName(none), none);
        }
    }

    private static String entry(String id, String name, double npc) {
        return "{\"id\":\"" + id + "\",\"material\":\"STONE\",\"name\":\"" + name + "\""
                + (npc > 0 ? ",\"npc_sell_price\":" + npc : "") + "}";
    }

    /** The real pairs of Hypixel's item list on 2026-12-24, with their NPC prices and whether the Bazaar trades them. */
    @Test
    void twinNamesMeanTheItemThatIsTraded() throws DataFormatException {
        String items = "{\"success\":true,\"items\":[" + String.join(",",
                entry("BUILDER_CACTUS", "Cactus", 10), entry("CACTUS", "Cactus", 1.5),
                entry("BUILDER_MELON", "Melon", 10), entry("MELON_BLOCK", "Melon", 4.5),
                entry("HAY_BALE", "Hay Bale", 0), entry("HAY_BLOCK", "Hay Bale", 22),
                entry("CAPSAICIN_EYEDROPS", "Capsaicin Eyedrops", 0),
                entry("CAPSAICIN_EYEDROPS_NO_CHARGES", "Capsaicin Eyedrops", 0),
                entry("CAULDRON", "Cauldron", 0), entry("CAULDRON_ITEM", "Cauldron", 10),
                entry("PET_ITEM_SADDLE", "Saddle", 0), entry("SADDLE", "Saddle", 5),
                entry("ARMOR_SHOWCASE", "Armor Stand", 0), entry("ARMOR_STAND", "Armor Stand", 1),
                entry("BROWN_MUSHROOM", "Brown Mushroom", 3.5), entry("BUILDER_BROWN_MUSHROOM", "Brown Mushroom", 10),
                entry("ENCHANTED_HAY_BALE", "Enchanted Hay Bale", 64000),
                entry("ENCHANTED_HAY_BLOCK", "Enchanted Hay Bale", 0)) + "]}";
        var products = new java.util.StringJoiner(",", "{\"success\":true,\"products\":{", "}}");
        for (String id : List.of("CACTUS", "MELON_BLOCK", "CAPSAICIN_EYEDROPS_NO_CHARGES", "BROWN_MUSHROOM",
                "ENCHANTED_HAY_BALE")) {
            products.add("\"" + id + "\":{\"quick_status\":{\"buyPrice\":9,\"sellPrice\":7}}");
        }
        var catalog = ItemCatalog.parse(items.getBytes(StandardCharsets.UTF_8));
        var prices = new PriceService((uri, etag, max) ->
                new DataFetcher.Response(200, products.toString().getBytes(StandardCharsets.UTF_8), Optional.empty()),
                Optional.empty(), folder, Runnable::run, Clock.systemUTC(), () -> catalog, event -> {});
        var right = Map.of("Cactus", "CACTUS", "§aMelon", "MELON_BLOCK", "hay bale", "HAY_BLOCK",
                "Cauldron", "CAULDRON_ITEM", "Saddle", "SADDLE", "Armor Stand", "ARMOR_STAND",
                "Brown Mushroom", "BROWN_MUSHROOM", "Enchanted Hay Bale", "ENCHANTED_HAY_BALE");
        // Before the Bazaar has loaded, or without a connection.
        right.forEach((name, id) -> assertEquals(Optional.of(id), prices.idForName(name), name));
        assertEquals(Optional.of("CAPSAICIN_EYEDROPS"), prices.idForName("Capsaicin Eyedrops"));
        long version = prices.catalogVersion();
        prices.tick(true);
        prices.tick(true);
        assertTrue(prices.catalogVersion() > version, "remembered ids are asked for again");
        right.forEach((name, id) -> assertEquals(Optional.of(id), prices.idForName(name), name));
        assertEquals(Optional.of("CAPSAICIN_EYEDROPS_NO_CHARGES"), prices.idForName("Capsaicin Eyedrops"));
        assertEquals(1.5, prices.npcSell(prices.idForName("Cactus").orElseThrow()).getAsDouble());
    }

    /** Real pairs of Hypixel's list on 2026-12-30. Our menu recording of 2026-12-14 shows a God Potion as GOD_POTION_2. */
    @Test
    void aNameMeansThePlainItemThatCanBeTraded() throws DataFormatException {
        String items = "{\"success\":true,\"items\":[" + String.join(",",
                entry("STARRED_TERMINATOR", "Terminator", 0), entry("TERMINATOR", "Terminator", 0),
                entry("STARRED_WARDEN_HELMET", "Warden Helmet", 0), entry("WARDEN_HELMET", "Warden Helmet", 0),
                entry("STARRED_THORNS_BOOTS", "Spirit Boots", 100000), entry("THORNS_BOOTS", "Spirit Boots", 100000),
                entry("BONZO_MASK", "Bonzo's Mask", 0), entry("STARRED_BONZO_MASK", "Bonzo's Mask", 0),
                entry("GOD_POTION", "God Potion", 0).replace("}", ",\"soulbound\":\"COOP\"}"),
                entry("GOD_POTION_2", "God Potion", 0)) + "]}";
        var catalog = ItemCatalog.parse(items.getBytes(StandardCharsets.UTF_8));
        Map.of("Terminator", "TERMINATOR", "Warden Helmet", "WARDEN_HELMET", "Spirit Boots", "THORNS_BOOTS",
                "Bonzo's Mask", "BONZO_MASK", "God Potion", "GOD_POTION_2")
                .forEach((name, id) -> assertEquals(Optional.of(id), catalog.idForName(name), name));
    }

    /** Hypixel moved Looting to a new product and left the old one listed without orders. */
    @Test
    void lootingMeansTheProductThatIsTraded() {
        var listed = java.util.Set.of("ENCHANTMENT_LOOTING_7", "ENCHANTMENT_LOOTING_NEW_7", "ENCHANTMENT_LOOTING_3");
        assertEquals(Optional.of("ENCHANTMENT_LOOTING_NEW_7"), ProductNames.find("Looting VII", listed::contains));
        assertEquals(Optional.of("ENCHANTMENT_LOOTING_3"), ProductNames.find("Looting III", listed::contains));
    }

    @Test
    void downloadsWhileOnSkyblockAndPicksTheRightPrice() throws DataFormatException {
        List<URI> asked = new ArrayList<>();
        DataFetcher hypixel = (uri, etag, max) -> {
            asked.add(uri);
            return new DataFetcher.Response(200, BAZAAR.getBytes(StandardCharsets.UTF_8), Optional.empty());
        };
        DataFetcher github = (uri, etag, max) -> {
            asked.add(uri);
            String body = uri.getPath().endsWith("/averages.json")
                    ? "{\"day\":{\"HYPERION\":9.4E8},\"three_days\":{\"HYPERION\":9.3E8}}"
                    : uri.getPath().endsWith("/clean_bin.json")
                    ? "{\"prices\":{\"HYPERION\":9.6E8},\"listings\":{\"HYPERION\":4}}" : LOWEST_BIN;
            return new DataFetcher.Response(200, body.getBytes(StandardCharsets.UTF_8), Optional.empty());
        };
        ItemCatalog catalog = ItemCatalog.parse(ITEMS.getBytes(StandardCharsets.UTF_8));
        List<PricesUpdated> events = new ArrayList<>();
        PriceService prices = new PriceService(hypixel,
                Optional.of(new PriceService.Source(URI.create("https://github.com/x/lowest_bin.json"), github)),
                folder, Runnable::run, Clock.fixed(Instant.parse("2026-12-14T00:00:00Z"), ZoneOffset.UTC),
                () -> catalog, events::add);

        prices.tick(false); // loads the (missing) cache
        prices.tick(false); // not on SkyBlock: nothing is downloaded
        assertTrue(asked.isEmpty());
        prices.tick(true);
        assertEquals(4, asked.size());
        assertEquals(4, prices.cleanBin("hyperion").orElseThrow().listings());
        assertTrue(asked.contains(URI.create("https://github.com/x/averages.json")), "next to the lowest BIN file");
        assertEquals(4, events.size());
        assertEquals(9.4e8, prices.averageBin("hyperion", 1).getAsDouble());
        assertEquals(9.3e8, prices.averageBin("HYPERION", 3).getAsDouble());
        assertTrue(prices.averageBin("HYPERION", 7).isEmpty());

        assertEquals(170.5, prices.bazaarBuy("enchanted_diamond").getAsDouble());
        assertTrue(prices.bazaarProducts().contains("ENCHANTED_DIAMOND"));
        assertThrows(UnsupportedOperationException.class, () -> prices.bazaarProducts().clear());
        assertTrue(prices.bazaarSell("ENCHANTMENT_ULTIMATE_WISE_5").isEmpty());
        assertEquals(128, prices.npcSell("ENCHANTED_DIAMOND").getAsDouble());
        assertEquals(160.2, prices.value(item("ENCHANTED_DIAMOND", Map.of(), Optional.empty(), Map.of(), 64))
                .getAsDouble());
        assertEquals(9.5e8, prices.value(item("HYPERION", Map.of(), Optional.empty(), Map.of(), 1)).getAsDouble());
        assertTrue(prices.value(item("NOTHING", Map.of(), Optional.empty(), Map.of(), 1)).isEmpty());

        prices.tick(true); // not due again for five minutes
        assertEquals(4, asked.size());
        assertTrue(folder.resolve("bazaar.json").toFile().exists());
    }

    @Test
    void npcValuation() throws DataFormatException {
        var mode = new java.util.concurrent.atomic.AtomicReference<>(Valuation.MARKET);
        var events = new ArrayList<PricesUpdated>();
        var catalog = ItemCatalog.parse(ITEMS.getBytes(StandardCharsets.UTF_8));
        DataFetcher fetcher = (uri, etag, max) ->
                new DataFetcher.Response(200, BAZAAR.getBytes(StandardCharsets.UTF_8), Optional.empty());
        var prices = new PriceService(fetcher, Optional.empty(), folder, Runnable::run, Clock.systemUTC(),
                () -> catalog, events::add, mode::get);
        prices.tick(true);
        prices.tick(true);
        String id = "ENCHANTED_DIAMOND";
        var diamond = item(id, Map.of(), Optional.empty(), Map.of(), 64);
        assertEquals(160.2, prices.worth(diamond).orElseThrow());
        assertEquals(prices.valueOf(id), prices.worthOf(id));
        mode.set(Valuation.NPC);
        prices.tick(false);
        prices.tick(false);
        assertEquals(128, prices.worth(diamond).orElseThrow());
        assertEquals(128, prices.worthOf(id).orElseThrow());
        assertTrue(prices.worthOf("HYPERION").isEmpty());
        assertTrue(prices.worth(item("HYPERION", Map.of(), Optional.empty(), Map.of(), 1)).isEmpty());
        assertEquals(160.2, prices.value(diamond).orElseThrow());
        assertEquals(160.2, prices.valueOf(id).orElseThrow());
        mode.set(Valuation.MARKET);
        prices.tick(false);
        assertEquals(2, events.stream().filter(e -> e.source() == PricesUpdated.Source.VALUATION).count());
    }
}
