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

    private static final Vec3 LEAF = HuntPlaces.of("hideonleaf").getFirst();

    private List<CritterSpots.Spot> leaves(int limit, long now) {
        return spots.next(WORLD, LEAF, Set.of(HIDEONLEAF), limit, 500, 100, now);
    }

    @Test void listedPlacesOnlyForAPlayerWhoMeetsThem() {
        assertEquals(List.of(), leaves(100, 0));
        spots.learn(WORLD, BIRRIES, LEAF, 0);
        assertEquals(List.of(), leaves(100, 0), "another critter says nothing");
        spots.learn(WORLD, HIDEONLEAF, LEAF.add(100, 0, 0), 0);
        assertEquals(52, leaves(100, 1).size());
        assertEquals(LEAF, leaves(1, 1).getFirst().position());
        assertEquals(1, leaves(100, CritterSpots.HUNTING_MS + 1).size(), "rests half an hour after the last one");
        assertEquals(2, spots.count(WORLD));
        assertEquals(2, spots.encode().lines().count(), "never saved");
    }

    @Test void ownFindsStandForTheListedPlaceBesideThem() {
        var find = LEAF.add(3, 1, 0);
        spots.learn(WORLD, HIDEONLEAF, find, 0);
        var next = leaves(100, 1);
        assertEquals(51, next.size());
        assertEquals(find, next.getFirst().position());
        assertTrue(next.stream().noneMatch(s -> s.position().equals(LEAF)));
        // Two listed places 5.5 blocks apart, and a find between them.
        var pair = HuntPlaces.of("hideonleaf").stream().filter(p -> p.x() == -672 || p.equals(new Vec3(-670, 114, -77))).toList();
        assertEquals(2, pair.size());
        spots.learn(WORLD, HIDEONLEAF, pair.getFirst().add(-1, 0, 2), 1);
        assertEquals(51, leaves(100, 2).size(), "one find, one place");
    }

    @Test void listedPlacesAreCheckedAndStayInsideTheCap() {
        spots.learn(WORLD, HIDEONLEAF, LEAF.add(0, 0, 300), 0);
        spots.check(WORLD, LEAF, s -> false, 10);
        assertNotEquals(LEAF, leaves(1, 11).getFirst().position());
        assertEquals(LEAF, leaves(1, 110).getFirst().position());
        spots.caught(WORLD, HIDEONLEAF, LEAF.add(6, 0, 0), 120);
        assertNotEquals(LEAF, leaves(1, 121).getFirst().position());
        for (int i = 0; i < 189; i++) spots.learn(WORLD, HIDEONLEAF, new Vec3(5 * i, 64, 900), 200);
        assertEquals(200, spots.next(WORLD, LEAF, Set.of(HIDEONLEAF), 500, 5000, 0, 300).size());
        for (int i = 189; i < 220; i++) spots.learn(WORLD, HIDEONLEAF, new Vec3(5 * i, 64, 900), 201);
        assertEquals(200, spots.count(WORLD));
        assertTrue(spots.next(WORLD, LEAF, Set.of(HIDEONLEAF), 500, 5000, 0, 300).stream().allMatch(s -> s.seen() > 0));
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
