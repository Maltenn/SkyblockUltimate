package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import java.util.Optional;

class PestBonusTest {
    @Test
    void usesOnlyTabTime() {
        assertEquals(new PestBonus(PestBonus.State.ACTIVE, 135, 302, "5m 2s"),
                PestBonus.read(Optional.of("+135\uE051 5m 2s")));
        assertEquals(8, PestBonus.read(Optional.of("+200 8s")).seconds());
        assertEquals(PestBonus.INACTIVE, PestBonus.read(Optional.of("INACTIVE")));
        assertEquals(PestBonus.UNKNOWN, PestBonus.read(Optional.empty()));
        assertEquals(PestBonus.UNKNOWN, PestBonus.read(Optional.of("Unknown")));
        assertEquals(PestBonus.UNKNOWN, PestBonus.read(Optional.of("+200 5m 2m")));
    }
}
