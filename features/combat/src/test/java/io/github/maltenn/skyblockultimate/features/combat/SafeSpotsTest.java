package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.junit.jupiter.api.Test;

class SafeSpotsTest {
    @Test
    void noBundledCoordinates() {
        var data = SafeSpots.bundled();
        assertTrue(data.spots().isEmpty());
        assertEquals(0, data.skipped());
    }

    @Test
    void rowsAndComments() {
        var data = SafeSpots.parse("""
                # test
                kind,x,y,z,label,tier,status
                safe,1,2,3,A,,recorded
                safe,2,3,4,B,1,unverified
                safe,x,3,4,B,1,recorded
                safe,1,2,3,A,,other
                invalid
                """);
        assertEquals(3, data.skipped());
        assertEquals(2, data.spots().size());
        assertTrue(data.spots().getLast().uncertain());
    }

    @Test
    void personal() {
        String text = SafeSpots.add("0 0 0;bad", new Vec3(-.2, 1, 2), "a long label over sixteen");
        var own = SafeSpots.own(text);
        assertEquals(2, own.size());
        assertEquals(new Vec3(-1, 1, 2), own.getLast().block());
        assertEquals(16, own.getLast().label().length());
        String full = "1 2 3;".repeat(20);
        assertEquals(16, SafeSpots.own(full).size());
        assertEquals(full, SafeSpots.add(full, own.getFirst().block(), "test"));
    }
}
