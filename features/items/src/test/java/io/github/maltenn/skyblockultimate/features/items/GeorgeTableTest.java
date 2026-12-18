package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class GeorgeTableTest {
    @Test
    void skipsBadRows() {
        var table = new GeorgeTable("/skyblockultimate/george-test.csv");
        assertEquals(2000, table.coins("BEE;0").orElseThrow());
        assertEquals(500, table.coins("BLACK_CAT;4").orElseThrow());
        assertTrue(table.coins("BAT;2").isEmpty());
        assertTrue(table.coins("BAT;8").isEmpty());
    }

    @Test
    void shipsOnlyHeader() throws Exception {
        try (var input = getClass().getResourceAsStream("/skyblockultimate/george-prices.csv")) {
            assertNotNull(input);
            assertEquals("pet_key,coins,source", new String(input.readAllBytes(), StandardCharsets.UTF_8).strip());
        }
        assertTrue(GeorgeTable.BUNDLED.coins("BEE;0").isEmpty());
    }
}
