package io.github.maltenn.skyblockultimate.domain.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ItemReaderTest {
    @Test
    void petCandyInBothEncodings() {
        assertEquals(6, ItemReader.pet("""
                {"type":"WITCH","tier":"LEGENDARY","candyUsed":6}
                """, "").orElseThrow().candyUsed());
        for (int count : List.of(-1, 10)) {
            assertEquals(Math.max(0, count), ItemReader.pet(Map.of("type", "WITCH", "tier", "LEGENDARY",
                    "candyUsed", (double) count), "").orElseThrow().candyUsed());
        }
    }

    @Test
    void rarityIgnoresShinyPrefixAndShardId() {
        var armor = ItemReader.read(Map.of("id", "X"), "X",
                List.of("a SHINY MYTHIC DUNGEON CHESTPLATE a"), 1).orElseThrow();
        assertEquals(Rarity.MYTHIC, armor.rarity().orElseThrow());
        assertEquals("DUNGEON CHESTPLATE", armor.type());
        var shard = ItemReader.read(Map.of("id", "X"), "X", List.of("COMMON COMBAT SHARD (ID C9)"), 1).orElseThrow();
        assertEquals("COMBAT SHARD", shard.type());
    }

    /** Custom data as the platform hands it over: JSON from the item's NBT. */
    private static final String HYPERION = """
            {"id":"HYPERION","uuid":"7f1d","modifier":"heroic","rarity_upgrades":1,"upgrade_level":7,
             "hot_potato_count":15,"art_of_war_count":1,
             "enchantments":{"ultimate_wise":5,"sharpness":6},
             "gems":{"unlocked_slots":["COMBAT_0","SAPPHIRE_0"],"COMBAT_0":"PERFECT","COMBAT_0_gem":"JASPER",
                     "SAPPHIRE_1":{"quality":"FINE","uuid":"x"}},
             "ability_scroll":["IMPLOSION_SCROLL"],"timestamp":1700000000000}
            """;

    @Test
    void readsAWeapon() {
        SkyblockItem item = ItemReader.read(ItemReader.parseJson(HYPERION), "Heroic Hyperion",
                List.of("Gear Score: 1000", "", "a MYTHIC DUNGEON SWORD a"), 1).orElseThrow();
        assertEquals("HYPERION", item.id());
        assertEquals("7f1d", item.uuid().orElseThrow());
        assertEquals(Rarity.MYTHIC, item.rarity().orElseThrow());
        assertEquals("DUNGEON SWORD", item.type());
        assertTrue(item.isDungeonItem());
        assertTrue(item.recombobulated());
        assertEquals("heroic", item.reforge().orElseThrow());
        assertEquals(7, item.stars());
        assertEquals(15, item.hotPotatoBooks());
        assertTrue(item.artOfWar());
        assertEquals(Map.of("ultimate_wise", 5, "sharpness", 6), item.enchantments());
        assertEquals(Map.of("COMBAT_0", "PERFECT", "SAPPHIRE_1", "FINE"), item.gems());
        assertEquals(List.of("COMBAT_0", "SAPPHIRE_0"), item.unlockedGemSlots());
        assertTrue(item.attribute("ability_scroll").isPresent());
        assertEquals(Map.of("COMBAT_0", "JASPER"), item.attribute(ItemReader.GEM_TYPES).orElseThrow());
        assertEquals(1.7e12, item.number("timestamp").orElseThrow().doubleValue());
    }

    @Test
    void petIdentitySurvivesCaptureAndRejectsDamagedFields() {
        String first = "12345678-1234-1234-1234-123456789abc";
        String second = "22345678-1234-1234-1234-123456789abc";
        var pet = ItemReader.pet(Map.of("type", "BEE", "tier", "RARE", "uuid", second,
                "uniqueId", first.replace("-", ""), "active", true), "").orElseThrow();
        assertEquals(first, pet.uuid().orElseThrow().toString());
        assertTrue(pet.active().orElseThrow());
        var other = ItemReader.pet(Map.of("type", "BEE", "tier", "RARE", "uuid", second,
                "uniqueId", "broken", "active", "true"), "").orElseThrow();
        assertEquals(second, other.uuid().orElseThrow().toString());
        assertTrue(other.active().isEmpty());
        assertTrue(ItemReader.pet("{bad", "").isEmpty());
    }

    @Test
    void readsAPetFromItsJsonString() {
        String data = "{\"id\":\"PET\",\"petInfo\":\"{\\\"type\\\":\\\"ENDER_DRAGON\\\",\\\"tier\\\":\\\"LEGENDARY\\\","
                + "\\\"exp\\\":2.5E7,\\\"heldItem\\\":\\\"PET_ITEM_TIER_BOOST\\\"}\"}";
        SkyblockItem item = ItemReader.read(ItemReader.parseJson(data), "⭐ [Lvl 100] Ender Dragon", List.of(), 1)
                .orElseThrow();
        var pet = item.pet().orElseThrow();
        assertEquals("ENDER_DRAGON", pet.type());
        assertEquals(0, pet.candyUsed());
        assertEquals(Rarity.LEGENDARY, pet.tier());
        assertEquals(100, pet.level().getAsInt());
        assertEquals(2.5e7, pet.exp());
        assertEquals("PET_ITEM_TIER_BOOST", pet.heldItem().orElseThrow());
    }

    @Test
    void plainRarityLineAndOlderStars() {
        SkyblockItem item = ItemReader.read(Map.of("id", "LIVID_DAGGER", "dungeon_item_level", 3.0),
                "Livid Dagger", List.of("LEGENDARY DUNGEON SWORD"), 1).orElseThrow();
        assertEquals(Rarity.LEGENDARY, item.rarity().orElseThrow());
        assertFalse(item.recombobulated());
        assertEquals(3, item.stars());
        assertEquals(Rarity.VERY_SPECIAL, ItemReader.read(Map.of("id", "X"), "X", List.of("VERY SPECIAL"), 1)
                .orElseThrow().rarity().orElseThrow());
    }

    /** Skyblocker's captured auction of an Attribute Shard: the auction adds its lines under the rarity. */
    @Test
    void rarityAboveAnAuctionsLines() {
        var shard = ItemReader.read(Map.of("id", "ATTRIBUTE_SHARD"), "Attribute Shard", List.of("Trophy Hunter I", "",
                "Combine with items in the Attribute", "Fusion menu to apply attributes.", "", "COMMON", "-----------------",
                "Seller: [MVP+] FakeReal", "Buy it now: 14,500,000 coins", "", "Ends in: 06h 26m 28s", "", "Click to inspect!"),
                1).orElseThrow();
        assertEquals(Rarity.COMMON, shard.rarity().orElseThrow());
        // SkyHanni's known look-alike is not a rarity line.
        assertTrue(ItemReader.read(Map.of("id", "X"), "X", List.of("RARE CROP"), 1).orElseThrow().rarity().isEmpty());
    }

    @Test
    void notASkyblockItem() {
        assertTrue(ItemReader.read(Map.of(), "Glass Pane", List.of(), 1).isEmpty());
        assertTrue(ItemReader.read(ItemReader.parseJson("not json"), "x", List.of(), 1).isEmpty());
        // A lore without a rarity line leaves rarity empty rather than guessing.
        assertTrue(ItemReader.read(Map.of("id", "X"), "X", List.of("Click to open"), 1).orElseThrow().rarity().isEmpty());
    }

    @Test
    void customDataOfAnotherShapeCostsOnlyThatField() {
        SkyblockItem item = ItemReader.read(ItemReader.parseJson("""
                {"id":"HYPERION","uuid":5,"modifier":" ","rarity_upgrades":"1","upgrade_level":"x","dungeon_item_level":"5",
                 "hot_potato_count":{},"enchantments":[],"gems":{"unlocked_slots":5,"COMBAT_0_gem":7,"COMBAT_0":7,
                 "RUBY_0":{"quality":3}},"petInfo":"{","empty":null}
                """), "Hyperion", List.of(), 1).orElseThrow();
        assertTrue(item.uuid().isEmpty());
        assertTrue(item.reforge().isEmpty());
        assertTrue(item.rarity().isEmpty());
        assertTrue(item.recombobulated());
        assertEquals(5, item.stars());
        assertEquals(0, item.hotPotatoBooks());
        assertEquals(Map.of(), item.enchantments());
        assertEquals(Map.of(), item.gems());
        assertEquals(List.of(), item.unlockedGemSlots());
        assertTrue(item.pet().isEmpty());
        assertTrue(item.attribute("empty").isEmpty());
        for (String bad : List.of("", "null", "[]", "{", "5")) {
            assertEquals(Map.of(), ItemReader.parseJson(bad), bad);
        }
        for (Object id : new Object[] {5, " ", List.of()}) {
            assertTrue(ItemReader.read(Map.of("id", id), "X", List.of(), 1).isEmpty());
        }
    }

    @Test
    void petDataThatIsDamagedIsNoPet() {
        for (Object bad : List.of("", "null", "[]", "{}", "{\"type\":\"WITCH\"}", "{\"type\":5,\"tier\":\"LEGENDARY\"}",
                "{\"type\":\"WITCH\",\"tier\":\"\"}", 5, List.of())) {
            assertTrue(ItemReader.pet(bad, "").isEmpty(), bad.toString());
        }
        var pet = ItemReader.pet("{\"type\":\"WITCH\",\"tier\":\"EPIC\",\"exp\":\"x\",\"heldItem\":\"\",\"skin\":5,\"active\":\"yes\"}",
                "[Lvl 100] Chicken ✦").orElseThrow();
        assertEquals(0, pet.exp());
        assertTrue(pet.heldItem().isEmpty());
        assertTrue(pet.skin().isEmpty());
        assertTrue(pet.active().isEmpty());
        assertEquals(100, pet.level().orElseThrow());
    }
}
