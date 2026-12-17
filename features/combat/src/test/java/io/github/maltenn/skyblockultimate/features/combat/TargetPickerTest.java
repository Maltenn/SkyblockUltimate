package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class TargetPickerTest {
    private final TargetPicker picker = new TargetPicker();

    private Mob mob(int id, long hp, String owner) {
        Vec3 feet = new Vec3(id, 64, 0);
        return new Mob(id, "Zombie", OptionalInt.empty(), OptionalLong.of(hp), OptionalLong.empty(),
                owner != null, Optional.ofNullable(owner), "Me".equals(owner), List.of(), feet,
                Optional.of(Box.around(feet, 1, 2)));
    }

    private Mob scan(long millis, Mob... mobs) {
        Instant now = Instant.EPOCH.plusMillis(millis);
        picker.begin();
        for (Mob mob : mobs) {
            picker.offer(mob, TargetPicker.eligible(mob, false, false), mob.position().x(), 12, now);
        }
        return picker.finish(now);
    }

    @Test
    void nearestDropSticksThenSwitchesAndExpires() {
        assertNull(scan(0, mob(1, 100, null), mob(2, 100, null)));
        assertEquals(1, scan(200, mob(1, 90, null), mob(2, 90, null)).id());
        assertEquals(1, scan(1800, mob(1, 80, null), mob(2, 80, null)).id());
        assertEquals(1, scan(3299, mob(1, 80, null), mob(2, 70, null)).id());
        assertEquals(2, scan(3300, mob(1, 80, null), mob(2, 60, null)).id());
        assertNull(scan(9300, mob(2, 60, null)));
    }

    @Test
    void toleratesBriefMissingRead() {
        scan(0, mob(1, 100, null));
        scan(200, mob(1, 90, null));
        assertEquals(1, scan(1199).id());
        assertNull(scan(1200));
    }

    @Test
    void excludesOwnersAndDistantMobs() {
        for (long hp : List.of(100L, 90L)) {
            assertNull(scan(100 - hp, mob(1, hp, "Me"), mob(2, hp, "Other"), mob(13, hp, null)));
        }
    }
}
