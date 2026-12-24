package io.github.maltenn.skyblockultimate.core.terrain;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class TerrainPlaceTest {
    @Test
    void onlySharedMapsOutliveAVisit() {
        assertEquals(new TerrainPlace("hub", true), TerrainPlace.of("hub", false).orElseThrow());
        assertEquals(new TerrainPlace("spiders_den", true), TerrainPlace.of("combat_1", false).orElseThrow());
        assertFalse(TerrainPlace.of("dynamic", false).orElseThrow().fixed());
        assertFalse(TerrainPlace.of("garden", false).orElseThrow().fixed());
        assertFalse(TerrainPlace.of("crystal_hollows", false).orElseThrow().fixed());
        assertFalse(TerrainPlace.of("something_new", false).orElseThrow().fixed());
    }

    @Test
    void runsAreNeverRemembered() {
        for (String mode : new String[] {"dungeon", "kuudra", "mineshaft", "limbo", ""}) {
            assertTrue(TerrainPlace.of(mode, false).isEmpty(), mode);
        }
    }

    @Test
    void alphaIsAnotherWorldAndNamesAreSafe() {
        assertEquals("alpha-hub", TerrainPlace.of("hub", true).orElseThrow().id());
        assertEquals("______etc", TerrainPlace.of("../../etc", false).orElseThrow().id());
    }
}
