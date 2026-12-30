package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.MobClass.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class RoomCountTest {
    private final RoomCount room = new RoomCount();
    private final Vec3 player = new Vec3(0, 0, 0);
    private final Classified one = target(1, Kind.STARRED);

    private Classified target(int id, Kind kind) {
        return new Classified(MobClassTest.mob(id, "Zombie", "Zombie"), kind);
    }

    @Test
    void nearbyEvidence() {
        var far = target(25, Kind.STARRED);
        room.update(List.of(one, far), player, 24, 0);
        assertEquals(1, room.starredNear());
        assertFalse(room.lastStarredNear());
        room.onDied(25, 1);
        assertFalse(room.lastStarredNear());
        room.update(List.of(one, target(24, Kind.STARRED)), player, 24, 2);
        assertEquals(2, room.starredNear());
        assertEquals(Kind.STARRED, room.onDied(24, 3));
        assertTrue(room.last(1));
        assertFalse(room.last(24));
        room.update(List.of(one), player, 24, 60_003);
        assertFalse(room.lastStarredNear());
        assertEquals(2, room.starredKills());
    }

    @Test
    void aMinibossThatIsGoneFromBesideYouWasKilled() {
        var boss = target(9, Kind.MINIBOSS);
        room.update(List.of(boss, one), player, 24, 0);
        room.update(List.of(one), player, 24, 200);
        assertEquals(List.of(), room.vanished(200), "one missed reading is no death");
        room.update(List.of(one), player, 24, 600);
        assertEquals(List.of(9), room.vanished(600));
        room.update(List.of(one), new Vec3(500, 70, 500), 24, 600);
        assertEquals(List.of(), room.vanished(600), "the player went away, not the miniboss");
    }

    @Test
    void identityAndExpiry() {
        room.update(List.of(one, target(2, Kind.FEL), target(3, Kind.MINIBOSS)), player, 24, 0);
        room.update(List.of(), player, 24, 1);
        assertEquals(0, room.starredNear());
        assertEquals(Kind.NONE, room.onDied(4, 2));
        assertEquals(Kind.FEL, room.onDied(2, 3));
        assertEquals(Kind.NONE, room.onDied(2, 4));
        assertEquals(Kind.MINIBOSS, room.onDied(3, 9999));
        assertEquals(Kind.NONE, room.onDied(1, 10000));
        assertEquals(1, room.felKills());
        assertEquals(1, room.minibossKills());
        room.update(List.of(one), player, 24, 10001);
        room.reset();
        assertEquals(0, room.felKills() + room.minibossKills() + room.starredNear());
        assertEquals(Kind.NONE, room.onDied(1, 10002));
    }
}
