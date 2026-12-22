package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class TentacleBookTest {
    private final TentacleBook book = new TentacleBook();
    private final BacteFight fight = new BacteFight();
    private final Vec3 p = new Vec3(0, 94, 0);

    private BodySeen slime(int id, double x, double y, double width, double hp) {
        Vec3 pos = p.add(x, y, 0);
        return new BodySeen(id, "minecraft:slime", "", pos, Box.around(pos, width, width),
                OptionalDouble.of(hp), OptionalDouble.of(4));
    }

    private BodySeen npc(int id, double x) {
        var pos = p.add(x, 0, 0);
        return new BodySeen(id, "minecraft:player", "npc", pos, Box.around(pos, 1, 2));
    }

    private boolean scan(long now, BodySeen... bodies) {
        fight.phase = 3;
        return book.scan(List.of(bodies), List.of(), List.of(new NameTag(42, "Tagged", p.add(12, 3, 0))),
                fight, p, p.y(), now);
    }

    @Test
    void lowestValidGroundSlimesOnly() {
        fight.id = 8;
        assertTrue(scan(1, slime(1, 1, 3, 2, 4), slime(2, 0, -3, 4.3, 4), slime(3, 2, 3, 2, 4),
                slime(4, 4, 3.01, 2, 4), slime(5, 6, -3.01, 2, 4), slime(6, 8, 0, 1.99, 4),
                slime(7, 10, 0, 4.31, 4), slime(8, 14, 0, 3, 4), slime(9, 12, 0, 3, 4)));
        assertEquals(List.of(2), book.ground.stream().map(a -> a.body.id()).toList());
        scan(2, slime(1, 1.01, 3, 2, 4), slime(2, 0, -3, 4.3, 4));
        assertEquals(2, book.ground.size());
    }

    @Test
    void hitsHealthAndExpiry() {
        var s = slime(1, 0, 0, 3, 4);
        scan(0, s);
        var a = book.ground.getFirst();
        assertEquals("", a.label(3));
        book.hit(1, 0);
        book.hit(1, 499);
        assertEquals("1/4 hits", a.label(3));
        book.hit(1, 500);
        assertEquals("2/3 hits", a.label(4));
        assertEquals("2 hits", a.label(5));
        scan(600, slime(1, 0, 0, 3, 3));
        assertEquals("3/4", a.label(3));
        scan(700);
        assertFalse(scan(1599, s));
        assertTrue(scan(2599, s));
        assertEquals("", book.ground.getFirst().label(3));
        book.death(1, 2600);
        assertFalse(book.hit(1, 2601));
    }

    @Test
    void firstSightOnlyWithinSixAndThreeSeconds() {
        scan(0, slime(1, 0, 0, 3, 4), npc(2, 0));
        book.death(1, 100);
        scan(3100, npc(2, 0), npc(3, 6), npc(4, 6.01));
        assertEquals(List.of(npc(3, 6)), book.cysts);
        scan(3101, npc(4, 0), npc(5, 0));
        assertTrue(book.cysts.isEmpty());
    }
}
