package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class MaxHealthBookTest {
    private final MaxHealthBook book = new MaxHealthBook();

    private Mob read(int id, int level, long hp, long max) {
        Vec3 feet = new Vec3(id, 64, 0);
        Mob mob = new Mob(id, "Zombie", OptionalInt.of(level), OptionalLong.of(hp),
                max == 0 ? OptionalLong.empty() : OptionalLong.of(max), false, Optional.empty(), false,
                List.of(), feet, Optional.of(Box.around(feet, 1, 2)));
        book.observe(mob, Instant.EPOCH);
        return mob;
    }

    @Test
    void exactFamilyAndConflictingVariant() {
        var exact = new MaxHealthBook.Estimate(2000, true);
        assertEquals(exact, book.max(read(1, 90, 1900, 2000)));
        assertEquals(exact, book.max(read(2, 90, 900, 0)));
        assertEquals(new MaxHealthBook.Estimate(2100, false), book.max(read(3, 90, 2100, 0)));
        assertEquals(new MaxHealthBook.Estimate(800, false), book.max(read(4, 91, 800, 0)));
    }

    @Test
    void sharedPeakRisesAndClears() {
        Mob first = read(1, 90, 500, 0);
        read(2, 90, 750, 0);
        assertEquals(new MaxHealthBook.Estimate(750, false), book.max(first));
        read(2, 90, 900, 0);
        assertEquals(new MaxHealthBook.Estimate(900, false), book.max(first));
        book.clear();
        assertEquals(new MaxHealthBook.Estimate(500, false), book.max(first));
    }

    @Test
    void oldestFamilyEvictedBeforeIndividualExpires() {
        read(1, 1, 800, 1000);
        Mob lower = read(1, 1, 500, 0);
        for (int i = 2; i <= 513; i++) {
            read(i, i, 600, 0);
        }
        book.prune(Instant.EPOCH.plusSeconds(9));
        assertEquals(new MaxHealthBook.Estimate(800, false), book.max(lower));
        book.prune(Instant.EPOCH.plusSeconds(10));
        assertEquals(new MaxHealthBook.Estimate(500, false), book.max(lower));
    }

    @Test
    void anIdThatShowsAnotherMobAndAForgottenFamilyAreLookedUpAgain() {
        read(1, 90, 1500, 2000);
        assertEquals(new MaxHealthBook.Estimate(1500, false), book.max(read(1, 91, 700, 0)), "its own peak, not the family's");
        read(2, 90, 3000, 3000);
        assertEquals(new MaxHealthBook.Estimate(3000, true), book.max(read(1, 90, 700, 0)));
        for (int i = 100; i < 620; i++) read(i, i, 600, 0);
        read(1, 90, 700, 0);
        read(3, 90, 4000, 4000);
        assertEquals(new MaxHealthBook.Estimate(4000, true), book.max(read(1, 90, 700, 0)), "the family that is kept now");
    }
}
