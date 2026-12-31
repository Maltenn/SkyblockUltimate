package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.core.data.DataFormatException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class ItemCatalogTest {
    @Test
    void salvageReturnsSkipBadRows() throws DataFormatException {
        var catalog = ItemCatalog.parse("""
                {"success":true,"items":[
                  {"material":"SKULL_ITEM","id":"MOLTEN_BELT","salvages":[null,{},
                    {"type":"ESSENCE","essence_type":"CRIMSON","amount":1.5},
                    {"type":"ESSENCE","essence_type":"CRIMSON","amount":500}]},
                  {"material":"STICK","id":"BAD","salvages":{}},
                  {"material":"STICK","id":"NONE"}]}
                """.getBytes(StandardCharsets.UTF_8));
        var upgrades = new CatalogItemUpgrades(() -> catalog);
        var returns = upgrades.salvages("molten_belt");
        assertEquals(1, returns.size());
        assertEquals("ESSENCE_CRIMSON", returns.getFirst().id());
        assertEquals(500, returns.getFirst().amount());
        assertTrue(upgrades.salvages("NONE").isEmpty());
        assertTrue(upgrades.salvages("BAD").isEmpty());
    }

    /** Model id as NotEnoughUpdates-REPO records it for the item; the field as SkyHanni and SBO read it from the list. */
    @Test
    void keepsTheModelOfHypixelsPack() throws DataFormatException {
        var catalog = ItemCatalog.parse("""
                {"success":true,"items":[
                  {"material":"BOW","id":"TERMINATOR",
                   "item_model":"hypixel_skyblock:item/slayer/enderman/weapons/terminator"},
                  {"material":"BOW","id":"PLAIN_BOW","item_model":"minecraft:bow"},
                  {"material":"BOW","id":"OLD_BOW"},
                  {"material":"BOW","id":"ODD_BOW","item_model":{}}]}
                """.getBytes(StandardCharsets.UTF_8));
        assertEquals("hypixel_skyblock:item/slayer/enderman/weapons/terminator",
                catalog.appearance("TERMINATOR").orElseThrow().model().orElseThrow());
        for (String id : java.util.List.of("PLAIN_BOW", "OLD_BOW", "ODD_BOW")) {
            assertEquals("minecraft:bow", catalog.appearance(id).orElseThrow().item());
            assertTrue(catalog.appearance(id).orElseThrow().model().isEmpty(), id);
        }
    }

    /** The icon as the live recording of 2026-12-14 has it. Menu text loses it, so a name is found either way. */
    @Test
    void gemstonesAreFoundWithAndWithoutTheirIcon() throws DataFormatException {
        for (String icon : java.util.List.of("\uE01C ", "\u272F ", "")) {
            var catalog = ItemCatalog.parse(("""
                    {"success":true,"items":[{"material":"SKULL_ITEM","id":"FLAWED_TOPAZ_GEM","name":"%s"},
                      {"material":"STICK","id":"SHORT","name":"A Stick"}]}
                    """.replace("%s", icon + "Flawed Topaz Gemstone")).getBytes(StandardCharsets.UTF_8));
            for (String name : java.util.List.of("Flawed Topaz Gemstone", "\uE01C Flawed Topaz Gemstone", "\u272F flawed topaz gemstone")) {
                assertEquals(Optional.of("FLAWED_TOPAZ_GEM"), catalog.idForName(name), name);
            }
            assertEquals(Optional.of("SHORT"), catalog.idForName("A Stick"));
            assertTrue(catalog.idForName("Stick").isEmpty());
        }
    }

    @Test
    void colourDoesNotRequireCategory() throws DataFormatException {
        var catalog = sample();
        var upgrades = new CatalogItemUpgrades(() -> catalog);
        assertTrue(upgrades.facts("RED_SHIRT").isEmpty());
        assertEquals(OptionalInt.of(0xFF0080), upgrades.defaultColor("Red_Shirt"));
        assertTrue(upgrades.defaultColor("missing").isEmpty());
        assertEquals(0xFF0080, upgrades.defaultColors().get("RED_SHIRT"));
        assertFalse(upgrades.defaultColors().containsKey("missing"));
    }

    /** The shape of Hypixel's answer, trimmed to a few entries. Skin values are made up. */
    static final String SAMPLE = """
            {"success":true,"lastUpdated":1765700000000,"items":[
              {"material":"DIAMOND_SWORD","name":"Aspect of the End","tier":"RARE","id":"ASPECT_OF_THE_END"},
              {"material":"SKULL_ITEM","durability":3,"skin":{"value":"c2tpbi1h","signature":"c2ln"},
               "name":"Hyperion head","id":"SKIN_ITEM_A"},
              {"material":"SKULL_ITEM","durability":3,"skin":"c2tpbi1i","id":"SKIN_ITEM_B"},
              {"material":"LEATHER_CHESTPLATE","color":"255,0,128","id":"RED_SHIRT"},
              {"material":"INK_SACK","durability":4,"glowing":true,"id":"ENCHANTED_LAPIS_LAZULI"},
              {"material":"PAPER","id":"","name":"no id"},
              "not an object",
              {"id":"NO_MATERIAL"}
            ]}
            """;

    private static ItemCatalog sample() throws DataFormatException {
        return ItemCatalog.parse(SAMPLE.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void indexesSkinHashesAndIgnoresMalformedProperties() throws Exception {
        String payload = """
                {"textures":{"SKIN":{"url":"https://textures.minecraft.net/texture/abc123"}}}
                """;
        String skin = java.util.Base64.getEncoder().encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        String json = """
                {"items":[{"id":"DUNGEON_BOSS_KEY","material":"SKULL_ITEM","skin":"%1$s"},
                          {"id":"OVERFLUX_POWER_ORB","material":"SKULL_ITEM","category":"DEPLOYABLE",
                           "skin":{"value":"%1$s"}},
                          {"id":"BAD","material":"SKULL_ITEM","skin":"!!"},
                          {"id":"EMPTY","material":"SKULL_ITEM","skin":"e30="}]}
                """.formatted(skin);
        var catalogue = ItemCatalog.parse(json.getBytes(StandardCharsets.UTF_8));
        assertEquals(Optional.of("OVERFLUX_POWER_ORB"), catalogue.itemForTexture("abc123"));
        assertTrue(catalogue.itemForTexture("unknown").isEmpty());
    }

    @Test
    void readsEveryKindOfEntry() throws DataFormatException {
        ItemCatalog catalog = sample();
        assertEquals(5, catalog.size());
        assertEquals("Aspect of the End", catalog.names().get("ASPECT_OF_THE_END"));
        assertThrows(UnsupportedOperationException.class, () -> catalog.names().clear());
        assertEquals(3, catalog.skipped());
        assertEquals(1765700000000L, catalog.lastUpdated());
        assertEquals(Optional.of(ItemAppearance.of("minecraft:diamond_sword")), catalog.appearance("aspect_of_the_end"));
        assertEquals(Optional.of("c2tpbi1h"), catalog.appearance("SKIN_ITEM_A").orElseThrow().skin());
        assertEquals(Optional.of("c2tpbi1i"), catalog.appearance("SKIN_ITEM_B").orElseThrow().skin());
        assertEquals("minecraft:player_head", catalog.appearance("SKIN_ITEM_B").orElseThrow().item());
        assertEquals(OptionalInt.of(0xFF0080), catalog.appearance("RED_SHIRT").orElseThrow().dyeColor());
        ItemAppearance lapis = catalog.appearance("ENCHANTED_LAPIS_LAZULI").orElseThrow();
        assertEquals("minecraft:lapis_lazuli", lapis.item());
        assertTrue(lapis.glint());
        assertFalse(catalog.appearance("UNKNOWN").isPresent());
    }

    @Test
    void refusesAnswersThatAreNotAnItemList() {
        assertThrows(DataFormatException.class, () -> ItemCatalog.parse("[]".getBytes(StandardCharsets.UTF_8)));
        assertThrows(DataFormatException.class, () -> ItemCatalog.parse("{".getBytes(StandardCharsets.UTF_8)));
        assertThrows(DataFormatException.class,
                () -> ItemCatalog.parse("{\"success\":false,\"items\":[]}".getBytes(StandardCharsets.UTF_8)));
        assertThrows(DataFormatException.class, () -> ItemCatalog.parse("{\"success\":true}".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void colours() {
        assertEquals(OptionalInt.of(0x0A0B0C), ItemCatalog.color("10, 11, 12"));
        assertEquals(OptionalInt.empty(), ItemCatalog.color("300,0,0"));
        assertEquals(OptionalInt.empty(), ItemCatalog.color("red"));
    }

    @Test
    void categoryRequiredForFacts() throws Exception {
        var catalog = ItemCatalog.parse("""
                {"items":[{"id":"a","material":"STONE","category":"ACCESSORY","origin":"RIFT",
                  "rift_transferrable":true},{"id":"b","material":"STONE","tier":"EPIC"}]}
                """.getBytes(StandardCharsets.UTF_8));
        assertEquals(1, catalog.facts.size());
        var facts = catalog.facts.get("A");
        assertEquals("RIFT", facts.origin().orElseThrow());
        assertTrue(facts.riftTransferable());
        assertEquals(Optional.empty(), facts.tier());
        assertEquals(Optional.empty(), facts.recombobulatable());
    }

    @Test
    void museumMembershipsAndAliases() throws Exception {
        var catalog = ItemCatalog.parse("""
                {"items":[
                  {"id":"TOY","material":"STICK","museum_data":{"category":"COMBAT","game_stage":"STARTER",
                    "donation_xp":2,"parent":{"TOY":"TOY_2"},"mapped_item_ids":["STARRED_TOY"]}},
                  {"id":"HAT","material":"STONE","soulbound":"COOP","museum_data":{"category":"MINING",
                    "armor_set_donation_xp":{"KIT":4,"ALT":8},"parent":{"KIT":"KIT_2"}}},
                  {"id":"MEDAL","material":"STONE","museum":true},
                  {"id":"OTHER","material":"STONE"}]}
                """.getBytes(StandardCharsets.UTF_8));
        var api = new CatalogItemUpgrades(() -> catalog);
        assertEquals(4, api.museumEntries().size());
        var toy = api.museum("starred_toy").orElseThrow();
        assertEquals("TOY", toy.id());
        assertEquals("TOY_2", toy.upgradeTo().orElseThrow());
        assertEquals("STARTER", toy.gameStage());
        assertEquals(2, toy.xp());
        var hat = api.museum("HAT").orElseThrow();
        assertEquals("KIT", hat.set().orElseThrow());
        assertEquals("KIT_2", hat.upgradeTo().orElseThrow());
        assertTrue(hat.soulbound());
        assertTrue(api.museum("MEDAL").orElseThrow().special());
        assertTrue(api.museum("OTHER").isEmpty());
    }

    @Test
    void impossiblePricesAreLeftOut() throws DataFormatException {
        for (String price : new String[] {"1e999", "1e14", "-5", "0", "\"12\"", "null", "{}"}) {
            var catalog = ItemCatalog.parse(("{\"items\":[{\"id\":\"A\",\"material\":\"STONE\",\"npc_sell_price\":" + price
                    + ",\"motes_sell_price\":" + price + "},{\"id\":\"B\",\"material\":\"STONE\",\"npc_sell_price\":2.5}]}")
                    .getBytes(StandardCharsets.UTF_8));
            assertTrue(catalog.npcSellPrice("A").isEmpty(), price);
            assertTrue(catalog.motesSellPrice("A").isEmpty(), price);
            assertEquals(2.5, catalog.npcSellPrice("B").orElseThrow());
            assertEquals(2, catalog.size(), "the item itself stays");
        }
    }

    @Test
    void anAnswerThatIsNoItemListIsRefusedAndOddEntriesAreSkipped() throws DataFormatException {
        for (String bad : new String[] {"", "null", "[]", "{", "{}", "{\"items\":{}}", "{\"success\":false,\"items\":[]}"}) {
            assertThrows(DataFormatException.class, () -> ItemCatalog.parse(bad.getBytes(StandardCharsets.UTF_8)), bad);
        }
        var catalog = ItemCatalog.parse("""
                {"items":[null,5,[],{"id":{},"material":"STICK"},
                 {"id":"ODD","material":"STICK","durability":"x"},
                 {"id":"COLOR","material":"LEATHER_CHESTPLATE","color":"255,0,300","npc_sell_price":-5,"name":" "},
                 {"id":"SKIN","material":"SKULL_ITEM","skin":[],"npc_sell_price":1e300},
                 {"id":"GOOD","material":"STICK","npc_sell_price":4,"name":"§aGood"}]}
                """.getBytes(StandardCharsets.UTF_8));
        assertEquals(java.util.OptionalDouble.of(4), catalog.npcSellPrice("GOOD"));
        assertEquals(Optional.of("Good"), catalog.name("GOOD"));
        assertTrue(catalog.npcSellPrice("COLOR").isEmpty());
        assertTrue(catalog.npcSellPrice("SKIN").isEmpty(), "a price no item has is damage");
        assertTrue(catalog.name("COLOR").isEmpty());
        for (String text : new String[] {null, "", "1,2", "1,2,3,4", "a,b,c", "-1,0,0"}) {
            assertTrue(ItemCatalog.color(text).isEmpty(), text);
        }
    }
}
