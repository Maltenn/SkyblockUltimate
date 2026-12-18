package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.foraging.PlantKind.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class PlantSpotsTest {
    private final PlantSpots spots = new PlantSpots(forIsland("galatea"));
    private final Vec3 feet = new Vec3(0, 64, 0);
    private final Vec3 pos = feet.add(3, 0, 0);
    private final BlockSeen sea = new BlockSeen(SEA_LUMIES.block, pos, BlockSeen.Holder.PLACED, OptionalInt.empty());

    private void read(int n, long now) {
        spots.scan(List.of(sea), p -> n == 0 ? OptionalInt.empty() : OptionalInt.of(n), feet, 32, 12, 3, now);
    }

    private List<PlantSpots.Spot> marks() { return spots.visible(feet, 64, 48); }

    @Test
    void filtersKnownCountsAndIgnoresHolders() {
        read(2, 0);
        assertTrue(marks().isEmpty());
        read(3, 1);
        assertEquals(3, marks().getFirst().count().orElseThrow());
        read(0, 2);
        assertTrue(marks().getFirst().count().isEmpty());
        for (var holder : List.of(BlockSeen.Holder.WORN, BlockSeen.Holder.CARRIED)) {
            spots.scan(List.of(new BlockSeen(sea.block(), pos, holder, OptionalInt.of(9))),
                    p -> OptionalInt.of(4), feet, 32, 12, 3, 3);
            assertTrue(marks().isEmpty());
        }
    }

    @Test
    void memoryIsBoundedAndOnlyCoveredSpotsAreRemoved() {
        read(3, 0);
        spots.scan(List.of(), p -> OptionalInt.empty(), feet.add(0, 13, 0), 32, 12, 3, 1);
        assertEquals(1, spots.visible(feet.add(45, 0, 0), 64, 48).size());
        assertTrue(spots.visible(feet.add(70, 0, 0), 64, 48).isEmpty());
        assertTrue(marks().isEmpty());
        read(3, 2);
        spots.scan(List.of(), p -> OptionalInt.empty(), feet, 32, 12, 3, 3);
        assertTrue(marks().isEmpty());
    }

    @Test
    void changesAreImmediateAndCapUsesNearest() {
        for (int i = 50; i > 0; i--) {
            spots.changed(new BlockChanged("air", LUSHLILAC.block, feet.add(i, 0, 0), 0));
        }
        assertEquals(48, marks().size());
        assertEquals(1, marks().getFirst().x());
        assertEquals(48, marks().getLast().x());
        spots.touched(feet, 1);
        assertEquals(2, marks().getFirst().x());
        spots.changed(new BlockChanged(LUSHLILAC.block, "air", feet.add(1, 0, 0), 100));
        assertEquals(List.of(new PlantSpots.Pick(LUSHLILAC, OptionalInt.empty())), spots.expire(100));
        assertEquals(2, marks().getFirst().x());
    }

    @Test
    void countDropConfirmsOnceAndLateChangesDoNotCount() {
        read(4, 0);
        assertEquals(1, marks().size());
        spots.touched(pos, 0);
        assertTrue(marks().isEmpty());
        read(4, 100);
        assertTrue(marks().isEmpty());
        read(3, 500);
        assertEquals(List.of(new PlantSpots.Pick(SEA_LUMIES, OptionalInt.of(1))), spots.expire(500));
        assertEquals(1, marks().size());
        spots.touched(pos, 600);
        assertTrue(spots.expire(2600).isEmpty());
        assertEquals(1, marks().size());
        spots.touched(pos, 3000);
        read(1, 5001);
        assertTrue(spots.expire(5001).isEmpty());
        assertTrue(marks().isEmpty());
    }
}
