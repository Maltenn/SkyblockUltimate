package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.WornKind.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class WornKindTest {
    @Test
    void equipmentTypesAndLabels() {
        assertEquals(NECKLACE, ofTypeLine("EPIC NECKLACE").orElseThrow());
        assertEquals(CLOAK, ofTypeLine("MYTHIC CLOAK").orElseThrow());
        assertEquals(BELT, ofTypeLine("EPIC BELT").orElseThrow());
        assertEquals(GLOVES, ofTypeLine("LEGENDARY GLOVES").orElseThrow());
        assertEquals(GLOVES, ofTypeLine("a LEGENDARY BRACELET a").orElseThrow());
        assertEquals(GLOVES, ofTypeLine("VERY SPECIAL DUNGEON GLOVES").orElseThrow());
        assertEquals(CLOAK, ofType("DUNGEON CLOAK").orElseThrow());
        assertEquals("Bracelet", GLOVES.label("DUNGEON BRACELET"));
        assertEquals("Gloves", GLOVES.label("GLOVES"));
        for (String line : List.of("a MYTHIC HELMET a", "LEGENDARY PET", "Click for details!", "", "junk", "FAKE BELT")) {
            assertTrue(ofTypeLine(line).isEmpty(), line);
        }
    }
}
