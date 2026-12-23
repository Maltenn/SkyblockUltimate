package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.CritterKind.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class CritterSpotsTest {
    private final CritterSpots spots = new CritterSpots();
    private static final String WORLD = "galatea";
    private static final Vec3 HERE = new Vec3(-10, 64, 2);

    @Test void mergeAndReadPastCorruption() {
        spots.learn(WORLD, BIRRIES, HERE, 0);
        spots.learn(WORLD, BIRRIES, HERE.add(4, 0, 0), 10);
        spots.learn(WORLD, BIRRIES, HERE.add(5, 0, 0), 20);
        assertEquals(2, spots.count(WORLD));
        String saved = spots.encode();
        assertTrue(saved.startsWith("galatea|birries|-10,64,2|2|10"));
        assertEquals(3, spots.decode("bad\ngalatea|birries|a,b,c|1|2\n" + saved + "\nhub|unknown|0,0,0|1|2"));
        assertEquals(saved, spots.encode());
    }

    @Test void oldModesAndUnknownKindsDoNotLoseOtherRows() {
        assertEquals(1, spots.decode("foraging_2|birries|1,64,0|2|4\ngalatea|future|0,64,0|1|5\n"
                + "torrhus_canyon|hideonsun|3,64,0|1|6"));
        spots.learn(WORLD, SHELLWISE, HERE, 7);
        spots.learn(WORLD, CORALOT, HERE, 8);
        spots.learn("torrhus_canyon", BLUE_JAY, HERE, 9);
        assertEquals(0, spots.decode(spots.encode()));
        assertEquals(3, spots.count(WORLD));
        assertEquals(2, spots.count("torrhus_canyon"));
        assertTrue(spots.encode().contains("galatea|birries|1,64,0|2|4"));
    }

    @Test void dropLeastRecentlySeenOnlyInFullGroup() {
        spots.learn(WORLD, HIDEONLEAF, HERE, 0);
        spots.learn("foraging_2", BIRRIES, HERE, 0);
        for (int i = 0; i < 200; i++) spots.learn(WORLD, BIRRIES, HERE.add(5 * i, 0, 0), i);
        spots.learn(WORLD, BIRRIES, HERE, 201);
        spots.learn(WORLD, BIRRIES, HERE.add(1000, 0, 0), 202);
        assertEquals(201, spots.count(WORLD));
        assertEquals(1, spots.count("foraging_2"));
        var next = spots.next(WORLD, HERE, Set.of(BIRRIES), 2, 20, 100, 203);
        assertEquals(List.of(-10, 0), next.stream().map(CritterSpots.Spot::x).toList());
        assertEquals(1, spots.next(WORLD, HERE, Set.of(BIRRIES), 5, 9, 100, 203).size());
    }

    @Test void checkedPlacesAreTemporaryAndOccupiedOnesStayAvailable() {
        spots.learn(WORLD, BIRRIES, HERE, 0);
        spots.learn(WORLD, HIDEONLEAF, HERE, 0);
        spots.check(WORLD, HERE.add(5, 0, 0), Set.of(BIRRIES), 1);
        var kinds = Set.of(BIRRIES, HIDEONLEAF);
        var next = spots.next(WORLD, HERE, kinds, 3, 100, 50, 50);
        assertEquals(1, next.size());
        assertEquals(BIRRIES, next.getFirst().kind());
        assertEquals(2, spots.next(WORLD, HERE, kinds, 3, 100, 50, 51).size());
        spots.decode(spots.encode());
        assertEquals(2, spots.next(WORLD, HERE, kinds, 3, 100, 50, 2).size());
    }
}
