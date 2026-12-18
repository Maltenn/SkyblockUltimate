package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class GreenhouseReadTest {
    private static MenuItem item(int slot, String id, String... lore) {
        return new MenuItem(slot, "minecraft:" + id, Optional.empty(), 1, "", List.of(lore));
    }

    private static Menu menu(MenuItem... items) {
        return new Menu(Menu.UNKNOWN, "Crop Diagnostics", Optional.empty(), 54, List.of(items));
    }

    @Test
    void prefersReferenceSlotsAndFallsBack() {
        var early = item(1, "clock", "Next Stage: 20s");
        var beacon = item(2, "beacon", "Rewards: Wheat");
        var bucket = item(3, "water_bucket");
        var read = GreenhouseRead.read(menu(early, beacon, bucket, item(20, "clock", "Next Stage: 40m 20s"),
                item(21, "water_bucket", "This crop has enough water to"), item(24, "beacon", "Status: Harvestable")));
        assertEquals(2420, read.nextStageSeconds().orElseThrow());
        assertTrue(read.harvestable());
        assertEquals("ok", read.water().orElseThrow().id());
        var moved = GreenhouseRead.read(menu(early, beacon, bucket, item(20, "clock", "Next Stage: 0s")));
        assertEquals(20, moved.nextStageSeconds().orElseThrow());
        assertTrue(moved.drops());
        assertEquals("low", moved.water().orElseThrow().id());
        assertEquals(GreenhouseRead.Harvest.DROPS, GreenhouseRead.harvest(beacon));
    }

    @Test
    void harvestableWinsInEitherOrder() {
        String ready = "Status: Harvestable";
        String drops = "Drops: Wheat";
        assertEquals(GreenhouseRead.Harvest.READY, GreenhouseRead.harvest(item(24, "beacon", ready, drops)));
        assertEquals(GreenhouseRead.Harvest.READY, GreenhouseRead.harvest(item(24, "beacon", drops, ready)));
        assertEquals(GreenhouseRead.Harvest.GROWING, GreenhouseRead.harvest(item(24, "beacon")));
    }

    @Test
    void waterAndMissingItems() {
        for (String line : GreenhousePatterns.WATER_OK.examples()) {
            assertEquals("ok", GreenhouseRead.water(item(21, "water_bucket", line)).orElseThrow().id());
        }
        var empty = GreenhouseRead.read(menu(item(20, "clock", "Next Stage: ", "Next Stage: 0s")));
        assertTrue(empty.water().isEmpty());
        assertTrue(empty.nextStageSeconds().isEmpty());
        assertFalse(GreenhouseRead.isDiagnostics(new Menu(Menu.UNKNOWN, "Crop Analyzer",
                Optional.empty(), 54, List.of())));
    }
}
