package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BerberisMarkerTest {
    private final BerberisMarker markers = new BerberisMarker();
    private final Vec3 feet = new Vec3(0, 70, 0);
    private int reads;
    private List<VisibleBlock> bushes = List.of();
    private final VisibleBlocks visible = new VisibleBlocks() {
        public List<VisibleBlock> near(Set<String> ids, int radius) {
            assertEquals(8, radius);
            reads++;
            return bushes;
        }
    };

    private Vec3 spark(double x) {
        return markers.spark(new Vec3(x, 71.2, .5), 1, feet, visible, List.of());
    }

    @Test
    void nearestAndStillOnlyOnce() {
        bushes = List.of(new VisibleBlock(BerberisSignals.BUSH, feet, 0, 0),
                new VisibleBlock(BerberisSignals.BUSH, feet.add(1, 0, 0), 0, 0));
        spark(1.1);
        assertNull(spark(1.2));
        assertEquals(feet.add(1, 0, 0), spark(1.2));
        assertNull(spark(1.2));
        assertEquals(1, reads);
        assertFalse(markers.get(0).guessed());
        spark(3.7);
        assertNull(markers.get(0).settled());
        assertEquals(feet.add(1, 0, 0), markers.get(0).previous());
        spark(8);
        assertNull(markers.get(1).previous());
    }

    @Test
    void guessExpiryAndLimit() {
        bushes = List.of(new VisibleBlock(BerberisSignals.BUSH, feet.add(2, 0, 0), 0, 0));
        spark(-.1);
        spark(-.1);
        assertEquals(feet.add(-1, 0, 0), spark(-.1));
        assertTrue(markers.get(0).guessed());
        spark(2.5);
        assertNotNull(markers.get(1));
        spark(26);
        assertNull(markers.get(2));
        spark(6);
        spark(10);
        spark(14);
        assertEquals(4, BerberisMarker.LIMIT);
        markers.expire(feet, 600);
        assertNotNull(markers.get(3));
        markers.expire(feet, 601);
        for (int i = 0; i < 4; i++) assertNull(markers.get(i));
    }
}
