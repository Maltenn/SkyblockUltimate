package io.github.maltenn.skyblockultimate.domain.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.HashSet;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MenuTypesTest {
    private final PatternCatalog catalog = new PatternCatalog();

    MenuTypesTest() {
        MenuTypes.register(catalog);
    }

    private Optional<MenuTypes.Recognised> recognise(String title) {
        return MenuTypes.recognise(catalog, title);
    }

    @Test
    void recognisesTitlesAndTheirVaryingPart() {
        assertEquals("your_skills", recognise("Your Skills").orElseThrow().type());
        assertEquals("skill", recognise("Farming Skill").orElseThrow().type());
        assertEquals(Optional.of("Farming"), recognise("Bazaar ➜ Farming").orElseThrow().detail());
        MenuTypes.Recognised item = recognise("Farming ➜ Enchanted Hay Bale").orElseThrow();
        assertEquals("bazaar_item", item.type());
        assertEquals(Optional.of("Enchanted Hay Bale"), item.detail());
        assertEquals(Optional.of("Cobblestone Minion"), recognise("Cobblestone Minion XI").orElseThrow().detail());
        assertEquals(Optional.of("1/3"), recognise("Pets (1/3)").orElseThrow().detail());
        assertEquals(Optional.empty(), recognise("Pets").orElseThrow().detail());
        assertEquals("collection_category", recognise("Mining Collections").orElseThrow().type());
        assertEquals("collection", recognise("Chili Pepper Collection IX").orElseThrow().type());
        assertEquals("slayer_rng", recognise("Revenant Horror RNG Meter").orElseThrow().type());
        assertEquals("heart_of_the_mountain", recognise("Heart of the Mountain").orElseThrow().type());
        assertEquals("quiver", recognise("Quiver").orElseThrow().type());
        assertEquals(Optional.of("2/3"), recognise("(2/3) Quiver").orElseThrow().detail());
        assertTrue(recognise("Large Chest").isEmpty());
        assertEquals(Optional.empty(), recognise("Croesus").orElseThrow().detail());
        assertEquals(Optional.of("2/3"), recognise("(2/3) Croesus").orElseThrow().detail());
        assertTrue(recognise("Croesus (2/3)").isEmpty());
    }

    @Test
    void everyExampleIsRecognisedAsItsOwnType() {
        // Order matters: an earlier, more general type must not take a later type's titles.
        for (MenuTypes.Type type : MenuTypes.ALL) {
            for (String example : type.pattern().examples()) {
                assertEquals(type.id(), recognise(example).orElseThrow().type(), example);
            }
        }
        assertEquals(MenuTypes.ALL.size(), new HashSet<>(MenuTypes.ids()).size(), "type ids are unique");
    }
}
