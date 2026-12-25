package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EggSpotsTest {
    @Test void refinementAcrossProfiles() {
        var a = EggSpots.load("", "");
        assertTrue(a.counts().isEmpty());
        assertTrue(a.learn(new EggSpots.Spot("hub", 1, 2, 3, "near stairs", true)).added());
        assertEquals("1/19", a.counts().get("hub"), "counted again after a find");
        var b = EggSpots.load(a.export(), "");
        var result = b.learn(new EggSpots.Spot("hub", 4, 2, 3, "", false));
        assertFalse(result.added());
        assertTrue(result.firstVisit());
        assertEquals("hub,4,2,3,near stairs", b.export());
        var restored = EggSpots.load(b.export(), a.marks());
        assertTrue(restored.found(result.spot()));
        assertFalse(EggSpots.load(b.export(), "").found(result.spot()));
        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> EggSpots.load("hub,1,2,3,a\nhub,bad,2,3,b", "")).getMessage().contains("line 2"));
    }

    private static final EggSpots.Spot DOOR = new EggSpots.Spot("hub", -7, 84, 156, "Big useless door", false);

    /** Six blocks is how far an approximate find reaches, so no two places may be closer. */
    @Test void everyBundledPlaceStands() {
        var all = EggSpots.bundled();
        assertEquals(228, all.size());
        assertEquals(DOOR, all.stream().filter(s -> s.x() == -7 && s.z() == 156).findFirst().orElseThrow());
        for (var a : all) for (var b : all)
            assertTrue(a == b || !a.island().equals(b.island()) || a.point().distanceTo(b.point()) > 6, a + " " + b);
        var spots = EggSpots.load("", "");
        int seen = 0;
        for (String mode : List.of("hub", "farming_1", "foraging_1", "foraging_2", "foraging_3", "combat_1", "combat_3",
                "crimson_isle", "mining_1", "mining_2", "mining_3", "crystal_hollows", "dungeon_hub", "fishing_1",
                "lotus_atoll")) {
            var here = spots.here(Islands.id(mode));
            assertTrue(here.size() >= 15, mode);
            assertTrue(here.stream().noneMatch(spots::found));
            seen += here.size();
        }
        assertEquals(228, seen);
        assertEquals("", spots.export());
        assertEquals("", spots.marks());
    }

    @Test void ownFindsWinOverBundledPlaces() {
        var spots = EggSpots.load("", "");
        // Standing five blocks away only marks the place.
        var reached = spots.learn(new EggSpots.Spot("hub", -7, 80, 153, "", true));
        assertFalse(reached.added());
        assertEquals(DOOR, reached.spot());
        assertEquals("", spots.export());
        assertEquals("hub,-7,84,156", spots.marks());
        assertEquals(Map.of("hub", "1/18"), spots.counts());
        var exact = spots.learn(new EggSpots.Spot("hub", -8, 85, 156, "behind the door", false));
        assertEquals("hub,-8,85,156,behind the door", spots.export());
        assertFalse(exact.firstVisit());
        var again = EggSpots.load(spots.export(), spots.marks());
        assertEquals(18, again.here("hub").size());
        assertTrue(again.here("hub").contains(exact.spot()));
        assertTrue(again.found(exact.spot()));
    }

    /** Approximate spots saved before there was a list fold into the place they were found at. */
    @Test void oldApproximateSpotsFoldIn() {
        var spots = EggSpots.load("hub,-7,80,153,~near a door\nhub,-9,81,158,~\nhub,500,80,500,~far", "hub,-7,80,153");
        assertEquals(19, spots.here("hub").size());
        var door = spots.here("hub").stream().filter(s -> s.x() == -7 && s.z() == 156).findFirst().orElseThrow();
        assertEquals("near a door", door.name());
        assertTrue(spots.found(door));
    }

    /** The rows are shared, the visits are not: the next find of any profile drops an approximate row that folded in. */
    @Test void anotherProfileKeepsItsApproximateFind() {
        String rows = "hub,-7,80,153,~", mine = "hub,-7,80,153";
        assertTrue(door(EggSpots.load(rows, mine)));
        var other = EggSpots.load(rows, "");
        other.learn(new EggSpots.Spot("hub", 500, 80, 500, "", true));
        assertFalse(door(other));
        assertTrue(door(EggSpots.load(other.export(), mine)));
        // An exact find beside a place is another spot.
        assertFalse(door(EggSpots.load(rows.replace("~", "own"), mine)));
    }

    private static boolean door(EggSpots spots) {
        return spots.found(spots.here("hub").stream().filter(s -> s.x() == -7 && s.y() == 84).findFirst().orElseThrow());
    }

    @Test void brokenFileIsEmpty() {
        assertEquals(1, EggSpots.parse("# note\nisland,name,x,y,z,source,note\nhub,Door,1,2,3,WIKI,").size());
        assertEquals(List.of(), EggSpots.parse("hub,Door,1,2,3,WIKI,\nhub,Door,1,x,3,WIKI,"));
        assertEquals(List.of(), EggSpots.parse("hub,Door,1,2,3"));
    }
}
