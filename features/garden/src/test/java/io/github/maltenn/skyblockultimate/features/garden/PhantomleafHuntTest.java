package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.garden.PhantomleafFieldTest.*;

class PhantomleafHuntTest {
    @Test void movingDrumsNeverPlaceOrMoveSpots() {
        var hunt = new PhantomleafHunt();
        hunt.start(0);
        // The sounds belong to where the player was a moment ago.
        var moved = new Vec3(A.x() + 0.3, A.y(), A.z());
        assertTrue(hunt.hear(drum(A, 1000), Optional.of(moved), .01));
        assertTrue(hunt.spots().isEmpty());
        hunt.hear(drum(A, 1200), Optional.of(A), .01);
        assertTrue(hunt.spots().isEmpty());
        hunt.hear(drum(A, 1400), Optional.of(A), .01);
        var ring = hunt.spots();
        assertFalse(ring.isEmpty());
        hunt.hear(drum(A, 1600), Optional.of(moved), .01);
        assertEquals(ring, hunt.spots());
        assertFalse(hunt.restarted(1600));
    }

    @Test void lifecycle() {
        var hunt = new PhantomleafHunt();
        assertFalse(hunt.hear(drum(A, 0), Optional.of(A), .01));
        hunt.start(0);
        assertTrue(hunt.hear(drum(A, 1000), Optional.of(A), .01));
        assertFalse(hunt.expired(120000, 120));
        assertTrue(hunt.expired(121000, 120));
        assertTrue(hunt.end());
        assertFalse(hunt.end());
        assertTrue(hunt.spots().isEmpty());
    }
}
