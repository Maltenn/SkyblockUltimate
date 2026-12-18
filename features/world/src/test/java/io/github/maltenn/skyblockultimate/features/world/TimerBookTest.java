package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.RareKind.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.RareBook.Owner;
import java.util.*;
import org.junit.jupiter.api.Test;

class TimerBookTest {
    private static final Vec3 HERE = new Vec3(0, 64, 0);
    private final TimerBook book = new TimerBook();
    private final RareBook rare = new RareBook(m -> RareKind.of(m.name()).orElseThrow());

    TimerBookTest() { rare.seen(List.of(), HERE, 0); }

    private Mob mob(int id, RareKind kind, int hp, boolean own) {
        return new Mob(id, kind.word, OptionalInt.empty(), OptionalLong.of(hp), OptionalLong.of(100),
                false, Optional.empty(), own, List.of(), HERE, Optional.empty());
    }

    private List<TimerBook.Ended> scan(long now, Mob... mobs) {
        return book.apply(rare.seen(List.of(mobs), HERE, now), List.of(mobs), now);
    }

    private List<TimerBook.Ended> death(int id, long now) {
        rare.died(id, now);
        return book.died(id, now);
    }

    private void start(RareKind kind) {
        scan(0, mob(1, kind, 100, true));
        scan(100, mob(1, kind, 70, true));
    }

    @Test
    void overlappingDigsAndBystander() {
        rare.dug(INQUISITOR, HERE, 0);
        start(INQUISITOR);
        scan(200, mob(2, INQUISITOR, 50, false));
        assertTrue(death(2, 250).isEmpty());
        rare.dug(INQUISITOR, HERE, 300);
        scan(400, mob(3, INQUISITOR, 100, true));
        assertEquals(1, book.focus(HERE).orElseThrow().id);
        assertEquals(900, death(1, 1000).getFirst().fightMillis());
        assertTrue(book.tracks(3));
    }

    @Test
    void hitPhase() {
        start(KING);
        scan(5200);
        scan(45200, mob(1, KING, 50, false));
        var result = death(1, 46000).getFirst();
        assertEquals(Owner.OWN, result.owner());
        assertEquals(45900, result.fightMillis());
    }

    @Test
    void deathDuringSuspension() {
        start(KING);
        scan(5200);
        assertEquals(39900, death(1, 40000).getFirst().fightMillis());
    }

    @Test
    void expiryAndLimit() {
        start(KING);
        scan(5200);
        assertTrue(book.tick(125200).isEmpty());
        assertTrue(death(1, 125201).isEmpty());
        scan(130000, mob(2, SPHINX, 60, true));
        assertTrue(death(2, 1930001).isEmpty());
    }

    @Test
    void relinkOnlyOnePlausibleTag() {
        start(KING);
        scan(5200);
        scan(6000, mob(2, KING, 40, false));
        assertEquals(5900, book.focus(HERE).orElseThrow().millis(6000));
        scan(6100, mob(3, KING, 60, true));
        scan(12000);
        scan(13000, mob(4, KING, 30, false));
        assertTrue(book.tracks(2));
        assertTrue(book.tracks(3));
        assertEquals(2, book.count());
    }

    @Test
    void duplicateSignals() {
        start(KING);
        assertEquals(1, death(1, 500).size());
        assertTrue(scan(500, mob(1, KING, 0, true)).isEmpty());
        scan(600, mob(2, SPHINX, 100, true));
        assertTrue(scan(700, mob(2, SPHINX, 0, true)).getFirst().oneHit());
        assertTrue(death(2, 700).isEmpty());
    }

    @Test
    void hatchWithoutDeath() {
        start(KING);
        book.caught(KING, HERE, 500);
        var caught = scan(5500).getFirst();
        assertEquals(TimerBook.Finish.COCOONED, caught.outcome());
        assertEquals(400, caught.fightMillis());
        scan(5550, mob(2, SPHINX, 100, false));
        assertTrue(death(2, 5551).isEmpty());
        scan(5600, mob(3, KING, 100, false));
        scan(6000, mob(3, KING, 80, false));
        var hatch = death(3, 7000).getFirst();
        assertEquals(5100, hatch.hatchMillis());
        assertEquals(1000, hatch.fightMillis());
    }

    @Test
    void catchDuringSuspension() {
        start(KING);
        scan(5200);
        book.caught(KING, HERE, 6000);
        assertEquals(5900, book.tick(11000).getFirst().fightMillis());
        assertTrue(death(1, 12000).isEmpty());
    }

    @Test
    void normalDeathAndLateHatch() {
        start(KING);
        book.caught(KING, HERE, 500);
        assertEquals(TimerBook.Finish.KILLED, death(1, 550).getFirst().outcome());
        scan(20501, mob(2, KING, 100, false));
        assertTrue(death(2, 21000).isEmpty());
    }
}
