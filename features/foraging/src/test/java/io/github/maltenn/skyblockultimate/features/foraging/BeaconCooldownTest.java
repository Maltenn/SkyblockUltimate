package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import java.util.List;

class BeaconCooldownTest {
    @Test
    void durationsAndAvailability() {
        var pattern = BeaconCooldown.LINE.compiled();
        assertTrue(BeaconCooldown.read(List.of("Unknown", "Cooldown: AVAILABLE"), pattern).orElseThrow().ready());
        assertEquals(750, BeaconCooldown.read(List.of("Cooldown: 12m 30s"), pattern).orElseThrow().seconds());
        assertEquals(3720, BeaconCooldown.read(List.of("Cooldown: 1h 2m"), pattern).orElseThrow().seconds());
        assertEquals(45, BeaconCooldown.read(List.of("Cooldown: 45s"), pattern).orElseThrow().seconds());
        assertTrue(BeaconCooldown.read(List.of("Cooldown:", "Cooldown: -2s", "AVAILABLE"), pattern).isEmpty());
    }
}
