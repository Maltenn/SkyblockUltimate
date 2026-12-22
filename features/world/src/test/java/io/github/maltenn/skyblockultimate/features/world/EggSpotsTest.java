package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class EggSpotsTest {
    @Test void refinementAcrossProfiles() {
        var a = EggSpots.load("", "");
        assertTrue(a.counts().isEmpty());
        assertTrue(a.learn(new EggSpots.Spot("hub", 1, 2, 3, "near stairs", true)).added());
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
}
