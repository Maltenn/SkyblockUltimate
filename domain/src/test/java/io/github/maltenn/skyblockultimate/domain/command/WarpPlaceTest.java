package io.github.maltenn.skyblockultimate.domain.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class WarpPlaceTest {
    @Test
    void aWarpSaysWhereItLeads() {
        assertEquals("garden", WarpPlace.of("warp garden").orElseThrow().island());
        assertEquals("The Garden", WarpPlace.of("WARP  Garden").orElseThrow().name());
        assertEquals("crystal_hollows", WarpPlace.of("warp nucleus").orElseThrow().island());
        assertEquals("private_island", WarpPlace.of("is").orElseThrow().island());
        assertEquals("private_island", WarpPlace.of("warp home").orElseThrow().island());
        assertEquals("hub", WarpPlace.of("hub").orElseThrow().island());
        for (String other : List.of("", "warp", "warp nowhere", "visit Someone", "lobby", "warp hub now", "sbu warps")) {
            assertTrue(WarpPlace.of(other).isEmpty(), other);
        }
    }

    @Test
    void everyIslandWithAWarpHasANameAndAColor() {
        for (WarpCatalog warp : WarpCatalog.merge(List.of())) {
            assertTrue(WarpPlace.at(warp.island()).isPresent(), warp.island());
        }
        assertEquals("The Catacombs", WarpPlace.at("dungeon").orElseThrow().name());
        assertEquals("Glacite Mineshaft", WarpPlace.at("mineshaft").orElseThrow().name());
        assertTrue(WarpPlace.at("somewhere_new").isEmpty());
    }
}
