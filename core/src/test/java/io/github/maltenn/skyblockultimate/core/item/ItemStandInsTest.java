package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ItemStandInsTest {
    private static String item(ItemCatalog catalog, String key) {
        return catalog.picture(key).orElseThrow().item();
    }

    @Test
    void aPaperItemKeepsItsModelAndGetsAFittingPicture() throws Exception {
        var catalog = ItemCatalog.parse("""
                {"items":[
                {"id":"SUMMONING_EYE","material":"PAPER","item_model":"hypixel_skyblock:item/misc/summoning_eye"},
                {"id":"FINE_RUBY_GEM","material":"PAPER"},
                {"id":"DRAGON_CLAW","material":"PAPER","category":"REFORGE_STONE"},
                {"id":"SOME_LETTER","material":"PAPER"},
                {"id":"HYPERION","material":"IRON_SWORD","item_model":"hypixel_skyblock:item/sword/hyperion"}]}
                """.getBytes(StandardCharsets.UTF_8));
        assertEquals("minecraft:ender_eye", item(catalog, "SUMMONING_EYE"));
        assertEquals(Optional.of("hypixel_skyblock:item/misc/summoning_eye"),
                catalog.appearance("summoning_eye").orElseThrow().model());
        assertEquals("minecraft:redstone", item(catalog, "FINE_RUBY_GEM"));
        assertEquals("minecraft:flint", item(catalog, "DRAGON_CLAW"));
        assertEquals("minecraft:paper", item(catalog, "SOME_LETTER"));
        assertEquals("minecraft:iron_sword", item(catalog, "HYPERION"));
    }

    @Test
    void keysTheListLeavesOutHaveAPictureToo() {
        var none = ItemCatalog.EMPTY;
        assertEquals("minecraft:enchanted_book", item(none, "ENCHANTMENT_SHARPNESS_5"));
        assertEquals("minecraft:glowstone_dust", item(none, "ESSENCE_WITHER"));
        assertEquals("minecraft:bone_meal", item(none, "INK_SACK:15"));
        assertTrue(none.picture("PET:GUARDIAN").isEmpty() && none.picture("A:99999999999").isEmpty());
        assertTrue(none.appearance("ESSENCE_WITHER").isEmpty(), "the list itself still says it does not know");
    }
}
