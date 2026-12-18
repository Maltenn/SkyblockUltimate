package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

class AltarTest {
    private final Altar altar = new Altar();

    @Test
    void attributionAndRecovery() {
        altar.mine(2);
        altar.mine(3);
        altar.other("Steve", 4);
        altar.other("Alex", 5);
        altar.other("Steve", 6);
        altar.recovered();
        assertEquals(1, altar.unknown());
        var fight = altar.spawned(DragonKind.WISE, Instant.EPOCH).orElseThrow();
        altar.down();
        assertEquals(1, fight.mine());
        assertEquals(4, fight.unknown());
        assertEquals(List.of("Steve", "Alex"), List.copyOf(fight.others().keySet()));
        assertEquals(2L, fight.others().get("Steve"));
    }

    @Test
    void boundsAndMissingNames() {
        for (int i = 0; i < 10; i++) altar.mine(8);
        assertEquals(8, altar.mine());
        for (int i = 0; i < 10; i++) altar.recovered();
        assertEquals(0, altar.mine());
        altar.other("Alex", 1);
        altar.other("Steve", 2);
        altar.total(1);
        assertEquals(1, altar.unknown());
    }

    @Test
    void duplicateEggAndDown() {
        altar.mine(1);
        assertTrue(altar.spawned(DragonKind.OLD, Instant.EPOCH).isPresent());
        assertTrue(altar.spawned(DragonKind.OLD, Instant.EPOCH.plusSeconds(60)).isEmpty());
        altar.reset();
        assertEquals(0, altar.mine());
        assertTrue(altar.spawned(DragonKind.OLD, Instant.EPOCH.plusSeconds(29)).isEmpty());
        assertTrue(altar.spawned(DragonKind.OLD, Instant.EPOCH.plusSeconds(30)).isPresent());
        altar.down();
        assertTrue(altar.spawned(DragonKind.WISE, Instant.EPOCH.plusSeconds(31)).isPresent());
    }
}
