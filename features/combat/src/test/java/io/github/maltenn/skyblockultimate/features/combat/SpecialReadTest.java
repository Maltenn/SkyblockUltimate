package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class SpecialReadTest {
    private final NormalHealth normal = new NormalHealth();
    private final OptionalInt level = OptionalInt.of(90);
    private final OptionalInt purple = OptionalInt.of(0xAA00AA);

    private Mob mob(String name, int max) {
        return new Mob(1, name, level, OptionalLong.of(max), OptionalLong.of(max), false, Optional.empty(),
                false, List.of("[Lv90] " + name + " " + max + "/" + max + "❤"), new Vec3(0, 0, 0), Optional.empty());
    }

    @Test
    void runicNeedsBasicTag() {
        var zombie = mob("Zombie", 4000);
        var s = SpecialRead.read(zombie, purple, true, normal).orElseThrow();
        assertEquals(SpecialKind.RUNIC, s.kind());
        assertEquals("tag", s.source());
        assertFalse(s.confirmed());
        assertEquals("Zombie", SpecialRead.baseName(zombie));
        assertTrue(SpecialRead.read(mob("Runic Minos Champion", 100), OptionalInt.empty(), true, normal).isEmpty());
        for (String line : List.of("☠ Zombie", "﴾ Zombie ﴿", "Spawned by: Alex", "Zombie")) {
            var excluded = new Mob(1, "Zombie", line.equals("Zombie") ? OptionalInt.empty() : level,
                    OptionalLong.empty(), OptionalLong.empty(), line.startsWith("☠") || line.startsWith("﴾"),
                    line.startsWith("Spawned") ? Optional.of("Alex") : Optional.empty(), false,
                    List.of(line), zombie.position(), Optional.empty());
            assertTrue(SpecialRead.read(excluded, purple, true, normal).isEmpty());
        }
    }

    @Test
    void corruptedAndBoth() {
        normal.observe("Zombie", level, 1000);
        var zombie = mob("aCorrupted Zombiea", 3000);
        assertEquals("Zombie", SpecialRead.baseName(zombie));
        var s = SpecialRead.read(zombie, OptionalInt.empty(), true, normal).orElseThrow();
        assertEquals(SpecialKind.CORRUPTED, s.kind());
        assertTrue(s.confirmed());
        var both = SpecialRead.read(zombie, purple, true, normal).orElseThrow();
        assertEquals(SpecialKind.BOTH, both.kind());
        assertFalse(both.confirmed());
        assertTrue(SpecialRead.read(mob(zombie.name(), 12000), purple, true, normal).orElseThrow().confirmed());
        var loose = new Mob(1, zombie.name(), OptionalInt.empty(), zombie.health(), zombie.maxHealth(), false,
                Optional.empty(), false, List.of(zombie.name()), zombie.position(), Optional.empty());
        assertEquals(SpecialKind.CORRUPTED, SpecialRead.read(loose, purple, true, normal).orElseThrow().kind());
    }

    @Test
    void healthFallbackRequiresMissingColours() {
        var zombie = mob("Zombie", 4000);
        assertTrue(SpecialRead.read(zombie, purple, false, normal).isEmpty());
        normal.observe("Zombie", level, 1000);
        assertTrue(SpecialRead.read(zombie, OptionalInt.empty(), true, normal).isEmpty());
        assertTrue(SpecialRead.read(mob("Zombie", 3000), purple, false, normal).isEmpty());
        var s = SpecialRead.read(zombie, purple, false, normal).orElseThrow();
        assertEquals("health", s.source());
        assertEquals(SpecialKind.RUNIC, s.kind());
        assertTrue(s.confirmed());
        assertEquals(SpecialKind.BOTH, SpecialRead.read(mob("Zombie", 12000), purple, false, normal)
                .orElseThrow().kind());
    }
}
