package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.SpringCharge.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.SpringCharge.Edge.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SpringChargeTest {
    private final SpringCharge charge = new SpringCharge();
    private final Vec3 feet = new Vec3(0, 64, 0);

    private Edge hear(String id, double x, boolean relative, boolean worn) {
        return charge.hear(new SoundHeard(id, 1, 1, feet.add(x, 1, 0), relative, 100),
                Optional.of(feet), worn);
    }

    @Test
    void localOnly() {
        assertEquals(NONE, hear(PLING, 0, false, false));
        assertEquals(NONE, hear(LAUNCH, 0, false, true));
        assertEquals(STEP, hear(PLING, 1.9, false, true));
        assertEquals(STEP, hear(PLING, 2, false, true));
        assertEquals(NONE, hear(PLING, 2.1, false, true));
        for (String id : new String[]{PLING, LAUNCH, EAT}) assertEquals(NONE, hear(id, 5, false, true));
        assertEquals(STEP, hear(PLING, 20, true, true));
        assertEquals(3, charge.steps());
        assertEquals(LAUNCHED, hear(LAUNCH, 0, false, true));
        assertEquals(0, charge.steps());
    }

    @Test
    void aborts() {
        hear(PLING, 0, false, true);
        assertEquals(NONE, charge.expire(799, 700));
        assertEquals(ABORTED, charge.expire(800, 700));
        hear(PLING, 0, false, true);
        assertEquals(ABORTED, hear(EAT, 0, false, true));
        hear(PLING, 0, false, true);
        assertEquals(ABORTED, hear(PLING, 0, false, false));
        hear(PLING, 0, false, true);
        assertEquals(ABORTED, charge.abort()); // world change
        assertEquals(0, charge.steps());
    }
}
