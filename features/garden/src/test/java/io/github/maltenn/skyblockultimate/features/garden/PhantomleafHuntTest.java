package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.garden.PhantomleafFieldTest.*;

class PhantomleafHuntTest {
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
