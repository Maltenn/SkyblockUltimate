package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.fishing.NessieRoute.*;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class NessieRouteTest {
    private final NessieRoute route = new NessieRoute();
    private final Vec3 cave = DELVE.point();
    private final Vec3 lake = cave.add(20, 0, 0);

    private Mob mob(int id, int percent, double width, Vec3 point) {
        return new Mob(id, "NeSsIe", OptionalInt.empty(), percent < 0 ? OptionalLong.empty() : OptionalLong.of(percent),
                OptionalLong.of(100), false, Optional.empty(), false, List.of(), point,
                width == 0 ? Optional.empty() : Optional.of(Box.around(point, width, 2)));
    }

    @Test
    void mustShrinkAtHalfAndReturnToSize() {
        assertNull(route.read(mob(1, 100, 4, cave), 0));
        assertNull(route.read(mob(1, 50, 4, cave), 1));
        assertNull(route.read(mob(1, -1, 2, cave), 2));
        assertFalse(route.active(DELVE, 2, false));
        assertEquals(new Change(1, DELVE, false), route.read(mob(1, 50, 2, cave), 3));
        assertNull(route.read(mob(1, 50, 2, DRAGON.point()), 4));
        assertEquals(new Change(1, DELVE, true), route.read(mob(1, 50, 4, cave), 5));
        assertNull(route.read(mob(1, 48, 4, cave), 6));
        assertFalse(route.active(DELVE, 6, true));
    }

    @Test
    void missingWidthCannotHideAFullSizeBodyAtTheEntrance() {
        route.read(mob(1, 100, 4, lake), 0);
        route.read(mob(1, 50, 0, lake), 1);
        assertNull(route.read(mob(1, 50, 4, cave), 2));
        assertFalse(route.active(DELVE, 2, false));
    }

    @Test
    void inclusiveHealthRangeWithoutBody() {
        for (int hp = 48; hp <= 52; hp++) {
            int id = hp;
            route.clear();
            route.read(mob(id, 100, 4, lake), 0);
            assertEquals(hp >= 49 && hp <= 51, route.read(mob(id, hp, 0, cave), 1) != null);
        }
    }

    @Test
    void onlyEntrancesWithNameTags() {
        assertNull(route.read(mob(1, 50, 0, cave.add(0, -15, 0)), 0));
        assertFalse(route.active(DELVE, 0, false));
        assertNull(route.read(mob(1, 50, 0, new Vec3(-661.5, 71, 6)), 1));
        assertNull(route.read(mob(1, 50, 0, cave.add(5.1, 0, 0)), 2));
        assertNull(route.read(new Mob(1, "", OptionalInt.empty(), OptionalLong.of(50), OptionalLong.of(100),
                false, Optional.empty(), false, List.of(), cave, Optional.empty()), 3));
        assertEquals(DELVE, route.read(mob(1, 50, 0, cave.add(5, 0, 0)), 4).mouth());
    }

    @Test
    void baselineIsSilentAndSmallWidthCannotProveReady() {
        assertNull(route.read(mob(1, 50, 2, cave), 0));
        assertTrue(route.active(DELVE, 0, true));
        assertNull(route.read(mob(1, 50, 4, cave), 1));
        assertEquals(new Change(1, DELVE, true), route.read(mob(1, 48, 4, cave), 2));
    }

    @Test
    void independentDeathsAndExpiry() {
        route.read(mob(1, 50, 0, cave), 0);
        route.read(mob(2, 100, 4, lake), 0);
        assertEquals(DRAGON, route.read(mob(2, 49, 2, DRAGON.point()), 1).mouth());
        route.died(1);
        assertFalse(route.active(DELVE, 2, false));
        assertTrue(route.active(DRAGON, 2, false));
        route.expire(60_001);
        assertFalse(route.active(DRAGON, 60_001, false));
    }

    @Test
    void markerTimeoutIsIndependentOfTrackLifetime() {
        for (int i = 0; i < 12; i++) route.read(mob(1, 50, 2, cave), i * 30_000L);
        assertFalse(route.active(DELVE, 330_000, true));
        assertTrue(route.active(DELVE, 330_000, false));
        route.expire(360_000);
        assertFalse(route.active(DELVE, 360_000, false));
    }
}
