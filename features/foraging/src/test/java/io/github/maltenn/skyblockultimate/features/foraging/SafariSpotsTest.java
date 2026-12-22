package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class SafariSpotsTest {
    @Test void mergeRetainLatestAndRecover() {
        var spots = new SafariSpots();
        spots.decode(null);
        spots.decode("broken;NaN,0,0,1,0;1,2,3,4,a");
        assertEquals(0, spots.size());
        for (int i = 0; i <= 40; i++) spots.learn(new Vec3(i * 10, 0, 0), i);
        spots.learn(new Vec3(14, 0, 0), 42);
        assertEquals(40, spots.size());
        var last = spots.places().getLast();
        assertEquals(2, last.seen());
        assertEquals(42, last.last());
        var copy = new SafariSpots();
        copy.decode("garbage;" + spots.encode());
        assertEquals(spots.places(), copy.places());
    }
}
