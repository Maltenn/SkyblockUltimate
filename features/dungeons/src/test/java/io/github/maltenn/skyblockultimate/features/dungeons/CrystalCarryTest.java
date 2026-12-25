package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonClass.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class CrystalCarryTest {
    private static final String JOB = "Right crystal, twice";
    private final CrystalCarry carry = new CrystalCarry();

    @Test void remindsOnlyWhoeverStillCarries() {
        carry.picked("Sam", true, 1_000);
        assertEquals(JOB, carry.line(BERSERK, JOB, 2_000), "still on the way");
        assertEquals("Place your crystal", carry.line(BERSERK, JOB, 5_000));
        assertEquals("Place your crystal", carry.line(TANK, "", 5_000), "whoever has it");
        assertEquals(OptionalLong.of(6_000), carry.active(1, 2, 7_000));
        assertEquals(JOB, carry.line(BERSERK, JOB, 8_000));
        carry.picked("Alex", false, 9_000);
        assertEquals(JOB, carry.line(BERSERK, JOB, 15_000), "somebody else's");
    }

    @Test void silentWhenTheFirstOfTwoCouldBeEither() {
        carry.picked("Sam", true, 0);
        carry.picked("Alex", false, 0);
        assertEquals(OptionalLong.empty(), carry.active(1, 2, 3_000));
        assertEquals(JOB, carry.line(BERSERK, JOB, 6_000));
    }

    @Test void theHotbarProvesIt() {
        carry.picked("Sam", true, 0);
        carry.picked("Alex", false, 0);
        assertEquals(OptionalLong.empty(), carry.hotbar(false, 100), "the slot comes after the line");
        assertEquals(OptionalLong.empty(), carry.hotbar(true, 200));
        assertEquals(OptionalLong.of(4_500), carry.hotbar(false, 4_500));
        assertEquals(OptionalLong.empty(), carry.hotbar(false, 5_000));
        assertEquals(JOB, carry.line(BERSERK, JOB, 6_000));
    }

    @Test void theCrystalsComeTwice() {
        carry.stunned(0);
        assertEquals("Right crystal again", carry.line(BERSERK, JOB, 1_000));
        assertEquals("Left crystal again", carry.line(ARCHER, "Left crystal, twice", 1_000));
        assertEquals("Hold the left pad", carry.line(TANK, "Hold the left pad", 1_000));
        carry.picked("Sam", true, 2_000);
        assertEquals(JOB, carry.line(BERSERK, JOB, 3_000));
        carry.stunned(20_000);
        assertEquals("", carry.line(BERSERK, JOB, 21_000));
        carry.reset();
        assertEquals(JOB, carry.line(BERSERK, JOB, 22_000));
    }
}
