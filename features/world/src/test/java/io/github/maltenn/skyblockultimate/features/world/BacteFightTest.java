package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class BacteFightTest {
    private final Vec3 p = new Vec3(0, 10, 0);
    private final BacteFight f = new BacteFight();

    private Mob boss(String name) {
        return new Mob(8, name, OptionalInt.empty(), OptionalLong.of(800), OptionalLong.of(1000),
                true, Optional.empty(), false, List.of(), p, Optional.of(Box.around(p, 4, 4)));
    }

    @Test
    void baselineAndExpiry() {
        assertFalse(f.read(boss("B"), p.add(20.01, 0, 0), 0));
        assertFalse(f.participant);
        assertEquals(-1, f.elapsed(100));
        f.read(boss("B"), p.add(20, 0, 0), 100);
        assertTrue(f.participant);
        f.read(null, p, 5099);
        assertEquals(1, f.phase);
        assertEquals(0, f.health);
        assertTrue(f.expire(5100));
        assertEquals(0, f.phase);
        assertFalse(f.participant);
    }

    @Test
    void replacementAndFinalDeath() {
        f.read(null, p, 0);
        assertTrue(f.read(boss("B"), p, 1));
        assertTrue(f.grow(4, 100));
        assertFalse(f.read(boss("Bac"), p, 101));
        assertEquals(4, f.phase);
        f.read(boss("Bact"), p, 200);
        assertFalse(f.death(8, 201));
        f.grow(5, 300);
        assertFalse(f.death(8, 301));
        f.read(boss("Bacte"), p, 400);
        assertFalse(f.death(7, 401));
        assertTrue(f.death(8, 402));
        assertEquals(401, f.elapsed(402));
        f.clear();
        assertFalse(f.read(boss("Bacte"), p, 403));
        assertFalse(f.death(8, 404));
    }
}
