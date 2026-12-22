package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.features.foraging.SafariCritter.Biome;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SafariCritterTest {
    @Test void lists() {
        assertEquals(9, SafariCritter.of(Biome.CAVERN).size());
        assertEquals(9, SafariCritter.of(Biome.FOREST).size());
        assertEquals(10, SafariCritter.of(Biome.HAUNTED).size());
        assertEquals(9, SafariCritter.of(Biome.ICY).size());
        assertEquals("Foxtrot", SafariCritter.of(Biome.FOREST).getFirst().name());
        assertEquals("Macaw", SafariCritter.of(Biome.FOREST).getLast().name());
        assertEquals(Rarity.RARE, SafariCritter.of(" mantis SHRIMP ").orElseThrow().rarity());
        assertEquals("Gimmiegold", SafariCritter.of("SPARKLING Gimmiegold").orElseThrow().name());
        assertEquals(Optional.of(0xFFFFFFFF), SafariCritter.color("Strongarm"));
        assertTrue(SafariCritter.of("Birries").isEmpty());
    }

    @Test void biomeFromTheArea() {
        assertEquals(Optional.of(Biome.ICY), Biome.in("⏣ Icy Biome"));
        assertEquals(Optional.of(Biome.HAUNTED), Biome.in("Haunted Biome"));
        assertTrue(Biome.in("Safari Entrance").isEmpty());
    }
}
