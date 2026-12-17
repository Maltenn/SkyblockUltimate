package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Set;
import org.junit.jupiter.api.Test;

class CreatureCatalogTest {
    private final CreatureCatalog catalog = new CreatureCatalog(Set.of("new beast"));

    @Test
    void catalogAndTiers() {
        assertEquals(8, catalog.all().size());
        assertEquals("LEGENDARY", catalog.resolve("sPhInX").minGriffin());
        assertEquals(catalog.resolve("Siamese Lynxes"), catalog.resolve("siamese lynx"));
        assertEquals("gaia_construct", catalog.resolve("Ancient Royal Gaia Construct").key());
        assertEquals(RareKind.INQUISITOR, catalog.resolve("Exalted Minos Inquisitor").kind());
        assertTrue(catalog.resolve("Ancient New Beast").rare());
        assertEquals(RareKind.OTHER_RARE, catalog.resolve("New Beast").kind());
    }

    @Test
    void learnsFullName() {
        var learned = catalog.resolve("New Visitor");
        assertFalse(learned.rare());
        assertEquals("new_visitor", learned.key());
        assertSame(learned, catalog.resolve("new  visitor"));
        assertNotNull(catalog.resolve(""));
        assertNotNull(catalog.resolve("???"));
    }
}
