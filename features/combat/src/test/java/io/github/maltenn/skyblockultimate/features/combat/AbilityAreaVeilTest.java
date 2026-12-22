package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class AbilityAreaVeilTest {
    private final AbilityAreaVeil veil = new AbilityAreaVeil();

    @Test
    void tentativeUntilInclusiveDeadlineAndDuplicateIgnored() {
        veil.cast(0);
        assertFalse(veil.confirmed(0));
        assertEquals(5500, veil.left(0, 5500));
        assertEquals(5500, veil.left(0, 5500));
        assertTrue(veil.confirm(1500, 1500, false));
        assertFalse(veil.confirm(1500, 1500, true));
        assertFalse(veil.confirm(1501, 1500, true));
        assertTrue(veil.confirmed(1501));
        assertEquals(4000, veil.left(1500, 5500));
        assertFalse(veil.expire(5499, 5500));
        assertTrue(veil.expire(5500, 5500));
        assertFalse(veil.expire(5500, 5500));
    }

    @Test
    void lateManaRequiresHeldWandAndStartsNow() {
        veil.cast(100);
        assertFalse(veil.confirm(1601, 1500, false));
        assertEquals(3999, veil.left(1601, 5500));
        assertTrue(veil.confirm(1601, 1500, true));
        assertEquals(5500, veil.left(1601, 5500));
    }

    @Test
    void rejectedRecastKeepsConfirmedTimerUntilAnotherConfirmedClick() {
        assertTrue(veil.confirm(0, 1500, true));
        veil.cast(1000);
        assertTrue(veil.confirmed(2600));
        assertEquals(2900, veil.left(2600, 5500));
        veil.cast(2700);
        assertTrue(veil.confirm(2800, 1500, false));
        assertEquals(5400, veil.left(2800, 5500));
    }

    @Test
    void zeroWindowAcceptsOnlySimultaneousClickUnlessHeld() {
        veil.cast(0);
        assertFalse(veil.confirm(1, 0, false));
        veil.cast(2);
        assertTrue(veil.confirm(2, 0, false));
        assertFalse(veil.confirm(2, 0, true));
        assertTrue(veil.confirm(3, 0, true));
    }
}
