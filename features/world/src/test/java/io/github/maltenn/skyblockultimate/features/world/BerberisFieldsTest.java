package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class BerberisFieldsTest {
    private final List<Boolean> first = new ArrayList<>();
    private final BerberisFields fields = new BerberisFields("", (order, fresh) -> first.add(fresh));

    private Vec3 p(int x) { return new Vec3(x, 70, 0); }

    private void burst(long start, int step) {
        for (int i = 0; i < 5; i++) fields.respawn(p(i * step), start + 500L * i);
        fields.tick(start + 5000);
    }

    @Test
    void learnsConfirmsAndReplaces() {
        burst(0, 3);
        assertEquals(5, fields.guide(p(0)).size());
        assertFalse(fields.encode().endsWith("!"));
        burst(6000, 3);
        assertTrue(fields.encode().endsWith("!"));
        burst(12000, 3);
        burst(18000, 2);
        assertFalse(fields.encode().endsWith("!"));
        assertEquals(p(2), fields.guide(p(0)).target(1));
        assertEquals(List.of(true, false, false), first);
    }

    @Test
    void splitAndGroupHorizontally() {
        fields.respawn(p(0), 0);
        fields.respawn(p(1), 500);
        fields.respawn(p(2), 3600);
        fields.respawn(p(2), 3650);
        fields.respawn(p(49), 3700);
        fields.respawn(p(3), 3800);
        fields.tick(6800);
        assertNull(fields.guide(p(0)));
        fields.respawn(p(0), 7000);
        fields.respawn(p(24).add(0, 12, 0), 7500);
        fields.respawn(p(1), 10500);
        fields.tick(13500);
        assertEquals(3, fields.guide(p(30)).size());
        assertNull(fields.guide(p(31)));
    }

    @Test
    void outOfSequenceAndCleared() {
        burst(0, 3);
        var f = fields.guide(p(0));
        fields.sync(p(0), true);
        assertEquals(1, f.index());
        fields.sync(p(9), true);
        fields.sync(p(8), true);
        assertEquals(4, f.index());
        assertEquals(p(9), f.broken());
        fields.sync(p(3), false);
        assertEquals(1, f.index());
        fields.sync(p(12), true);
        fields.sync(p(0), false);
        assertNull(fields.guide(p(0)));
        burst(6000, 3);
        assertEquals(0, fields.guide(p(0)).index());
    }
}
