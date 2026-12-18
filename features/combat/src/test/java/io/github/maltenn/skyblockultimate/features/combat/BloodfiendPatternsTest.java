package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class BloodfiendPatternsTest {
    @Test
    void twinclaws() {
        var timed = BloodfiendRead.twinclaws(List.of("TWINCLAWS 1.2s"));
        assertEquals(1.2, timed.seconds().orElseThrow());
        var bare = BloodfiendRead.twinclaws(List.of("TWINCLAWS"));
        assertTrue(bare.shown());
        assertTrue(bare.seconds().isEmpty());
        assertFalse(BloodfiendRead.twinclaws(List.of("Twinclaws", "TWINCLAWSX")).shown());
    }

    @Test
    void mania() {
        assertTrue(BloodfiendRead.mania(List.of("MANIA")));
        assertFalse(BloodfiendRead.mania(List.of("Mania", "MANIAC", "Voidcrazed Maniac")));
    }

    @Test
    void steak() {
        for (String line : BloodfiendPatterns.STEAK.examples()) assertTrue(BloodfiendRead.steak(List.of(line)));
        assertFalse(BloodfiendRead.steak(List.of("Bloodfiend III 1,312/1,800❤", "҉", "Bloodfiend III 312/1,800❤ ҉ extra")));
    }
}
