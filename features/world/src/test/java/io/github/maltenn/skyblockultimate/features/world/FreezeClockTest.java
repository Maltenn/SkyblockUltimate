package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;
import org.junit.jupiter.api.Test;

class FreezeClockTest {
    private final Vec3 centre = new Vec3(0, 64, 0);
    private final FreezeClock clock = new FreezeClock();
    private final CreatureCatalog catalog = new CreatureCatalog(Set.of());
    private final FightBook book = new FightBook(new FightBook.Options(32, true, 0, 0, Set.of(), 16));

    private FightBook.Seen mob(int id, String name, Vec3 p) {
        return new FightBook.Seen(id, p, MythTag.parse(name + " 40/50❤").orElseThrow(), catalog.resolve(name));
    }

    private void update(long now) {
        clock.update(book.fights(), Set.of("manticore"), now);
    }

    @Test
    void circleCooldownAndExpiry() {
        book.update(List.of(mob(1, "Sphinx", centre.add(3, 5, 4)), mob(2, "Sphinx", centre.add(4, 0, 4)),
                mob(3, "Sphinx", centre.add(0, -5.1, 0)), mob(4, "Manticore", centre),
                mob(5, "Gaia Construct", centre)), centre, 0);
        clock.cast(centre, 0);
        clock.cast(centre.add(30, 0, 0), 1500);
        update(1800);
        assertEquals("Freeze in 3.2s", clock.label(1, 1800));
        update(5000);
        assertEquals("Frozen 7.4s", clock.label(1, 7600));
        for (int id = 2; id <= 5; id++) assertEquals("", clock.label(id, 7600));
        assertTrue(clock.ending(9999).isEmpty());
        assertEquals(List.of(1), clock.ending(10000));
        assertTrue(clock.ending(10100).isEmpty());
        update(15000);
        assertFalse(clock.busy());
        assertEquals("", clock.label(1, 15000));
    }

    @Test
    void impactUsesLatestPositionAndSecondCastRenews() {
        clock.cast(centre, 0);
        book.update(List.of(mob(1, "Sphinx", centre)), centre, 4000);
        update(4000);
        book.update(List.of(mob(1, "Sphinx", centre.add(10, 0, 0))), centre, 5000);
        update(5000);
        assertFalse(clock.busy());
        clock.cast(centre, 6000);
        assertFalse(clock.busy());
        clock.cast(centre.add(10, 0, 0), 10000);
        update(15000);
        assertEquals(List.of(1), clock.ending(20000));
        clock.cast(centre.add(10, 0, 0), 20000);
        update(25000);
        assertEquals(List.of(1), clock.ending(30000));
        clock.reset();
        assertFalse(clock.busy());
        assertEquals("", clock.label(1, 30000));
    }
}
