package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CommonCrowdTest {
    private static final Optional<Vec3> ME = Optional.of(new Vec3(0, 64, 0));
    private final CommonCrowd crowd = new CommonCrowd();

    private static Mob mob(int id, String name, double x) {
        return new Mob(id, name, OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(), false,
                Optional.empty(), false, List.of(), new Vec3(x, 64, 0),
                Optional.of(Box.around(new Vec3(x, 64, 0), 1, 1)));
    }

    private Set<Integer> faded(List<Mob> mobs, long now) {
        return crowd.faded(mobs, "epic", 1, now);
    }

    @Test
    void rareAndUnknownNamesStaySolid() {
        var mobs = List.of(mob(1, "Squid", 10), mob(2, "Sea Emperor", 10), mob(3, "Zombie", 10),
                mob(4, "Guardian Defender", 10));
        assertEquals(Set.of(1, 4), faded(mobs, 0));
        assertEquals(Set.of(1), crowd.faded(mobs, "uncommon", 1, 0));
    }

    /** The first is the corrupted tag Feesh captured, as MobReader names it. */
    @Test
    void corruptedOnesFadeLikeTheOthers() {
        assertEquals(Set.of(1), faded(List.of(mob(1, "aCorrupted Squida", 10), mob(2, "aCorrupted Sea Emperora", 10)), 0));
    }

    @Test
    void startsWithACrowdAndDoesNotFlicker() {
        var four = List.of(mob(1, "Squid", 10), mob(2, "Squid", 11), mob(3, "Squid", 12), mob(4, "Squid", 13));
        assertEquals(Set.of(), crowd.faded(four.subList(0, 3), "epic", 4, 0));
        assertEquals(Set.of(1, 2, 3, 4), crowd.faded(four, "epic", 4, 0));
        assertEquals(Set.of(1, 2), crowd.faded(four.subList(0, 2), "epic", 4, 0));
        assertEquals(Set.of(), crowd.faded(four.subList(0, 1), "epic", 4, 0));
        assertEquals(Set.of(), crowd.faded(four.subList(0, 3), "epic", 4, 0));
    }

    @Test
    void theOneYouHitStaysSolidForFiveSeconds() {
        var mobs = List.of(mob(1, "Squid", 10), mob(2, "Squid", 14));
        crowd.hit(77, new Vec3(10, 64.5, 0), mobs, 0);
        assertEquals(Set.of(2), faded(mobs, 4999));
        assertEquals(Set.of(1, 2), faded(mobs, 5000));
    }

    @Test
    void damageComesFromWhoeverIsInReachElseFromFurtherAway() {
        var mobs = List.of(mob(1, "Sea Walker", 2), mob(2, "Sea Archer", 12), mob(3, "Sea Archer", 30));
        crowd.hurt(mobs, ME, 0);
        assertEquals(Set.of(2, 3), faded(mobs, 1));
        crowd.clear();
        crowd.hurt(mobs.subList(1, 3), ME, 0);
        assertEquals(Set.of(1, 3), faded(mobs, 1));
    }
}
