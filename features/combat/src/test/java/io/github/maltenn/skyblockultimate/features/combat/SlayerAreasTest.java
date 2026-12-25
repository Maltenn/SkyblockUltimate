package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.SlayerAreas.*;
import static io.github.maltenn.skyblockultimate.features.combat.SlayerAreas.Verdict.*;
import static io.github.maltenn.skyblockultimate.features.combat.SlayerLevels.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Set;
import org.junit.jupiter.api.Test;

class SlayerAreasTest {
    @Test
    void locations() {
        assertEquals(Set.of(ZOMBIE, WOLF), island("hub"));
        assertEquals(Set.of(SPIDER), island("combat_1"));
        assertEquals(Set.of(SPIDER, BLAZE), island("crimson_isle"));
        assertEquals(Set.of(WOLF), island("foraging_1"));
        assertEquals(Set.of(ENDERMAN), island("combat_3"));
        assertEquals(Set.of(VAMPIRE), island("rift"));
        assertEquals(island("hub"), here("hub", "Burning Desert"));
        assertEquals(WRONG_AREA, check(ZOMBIE, "combat_1", ""));
        assertEquals(OK, check(ZOMBIE, "hub", "Graveyard"));
        assertEquals(WRONG_AREA, check(ZOMBIE, "hub", "Ruins"));
        assertEquals(UNKNOWN, check(ZOMBIE, "hub", "Village"));
        assertEquals(WRONG_AREA, check(SPIDER, "hub", "Village"));
        assertEquals(WRONG_AREA, check(BLAZE, "crimson_isle", "Burning Desert"));
        assertEquals(NO_SLAYER_AREA, check(ENDERMAN, "mining_3", ""));
        assertEquals(IGNORED, check(ZOMBIE, "dungeon", ""));
        // Only the wolf cave on Galatea is a slayer area, not the island.
        assertEquals(OK, check(WOLF, "foraging_2", "Restless Cave"));
        assertEquals(WRONG_AREA, check(ZOMBIE, "galatea", "Restless Cave"));
        assertEquals(NO_SLAYER_AREA, check(WOLF, "foraging_2", "Moonglade Marsh"));
        // Our island ids work as well as Hypixel's modes.
        assertEquals(Set.of(SPIDER), island("spiders_den"));
        assertEquals(Set.of(WOLF), island("the_park"));
        assertEquals(Set.of(ENDERMAN), island("the_end"));
        assertEquals(Set.of(VAMPIRE), island("the_rift"));
        assertEquals(IGNORED, check(ZOMBIE, "kuudra", ""));
        assertEquals(IGNORED, check(ZOMBIE, "kuudras_hollow", ""));
        assertEquals("Spider's Den", islandName("combat_1"));
        assertEquals("The Rift", islandName("the_rift"));
        assertEquals("Hub · Graveyard, Crypts", where(ZOMBIE));
        assertEquals("Spider's Den · Burning Desert", where(SPIDER));
        assertEquals("Hub Ruins · The Park", where(WOLF));
        assertEquals("The End", where(ENDERMAN));
        assertEquals("Crimson Isle · Stronghold", where(BLAZE));
        assertEquals("The Rift", where(VAMPIRE));
    }
}
