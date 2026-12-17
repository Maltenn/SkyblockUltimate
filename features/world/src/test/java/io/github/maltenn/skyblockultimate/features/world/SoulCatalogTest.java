package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SoulCatalogTest {
    @Test
    void bundledAndSample() {
        assertEquals(0, SoulCatalog.BUNDLED.skipped());
        assertTrue(SoulCatalog.BUNDLED.souls().isEmpty());
        var result = SoulCatalog.csv("# test\nZone,✔ A,,,,WIKI,\nZone,B,1,2,3,RECORDED,note\nbad\nZ,C,1,,3,WIKI,");
        assertEquals(2, result.skipped());
        assertEquals(2, result.souls().size());
        assertEquals("A", result.souls().getFirst().name());
        assertTrue(result.souls().getFirst().pos().isEmpty());
        assertEquals("1,2,3", result.souls().getLast().pos().orElseThrow().encode());
    }

    @Test
    void importBounds() {
        var result = SoulCatalog.imports(" Z / A = -10000, -64, 2 ; B=1,319,10000\nC=1,2,3\n"
                + "D=1,320,3;E=1,-65,3;F=-10001,0,0;G=0,0,10001;H=no;=1,2,3");
        assertEquals(6, result.skipped());
        assertEquals(3, result.souls().size());
        assertEquals("Z", result.souls().getFirst().zone());
        assertEquals("", result.souls().getLast().zone());
    }
}
