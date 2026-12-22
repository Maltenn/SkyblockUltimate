package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PerkPicksTest {
    @Test
    void independentJobs() {
        for (int mask = 0; mask < 8; mask++) {
            boolean supplies = (mask & 1) != 0, stun = (mask & 2) != 0, extras = (mask & 4) != 0;
            var picks = new PerkPicks(supplies, stun, extras, "", "");
            assertEquals(supplies, picks.dim("Steady Hands"));
            assertEquals(supplies, picks.dim("Elle's Lava Rod"));
            assertEquals(stun, picks.dim("Human Cannonball"));
            assertEquals(stun, picks.dim("Mining Frenzy"));
            assertEquals(stun, picks.dim("Elle's Pickaxe"));
            assertEquals(extras, picks.dim("Bomberman"));
            assertEquals(extras, picks.dim("Auto Revive"));
        }
    }

    @Test
    void exceptionsAndBoundaries() {
        var picks = new PerkPicks(true, true, true, " , steady HANDS , one , ",
                " , Steady Hands, ONE, Rapid Fire , ,");
        assertFalse(picks.dim("Steady Hands IV"));
        assertFalse(picks.dim("One"));
        assertFalse(picks.dim("  "));
        assertTrue(picks.dim("rapid FIRE"));
        assertTrue(picks.dim("Rapid Fire III"));
        assertTrue(picks.dim("Rapid Fire 2"));
        assertFalse(picks.dim("Rapid Firestorm"));
        assertFalse(picks.dim("Rapid Fire Sale"));
    }

    @Test
    void bothListsStopAfter32NonblankNames() {
        var list = new StringBuilder();
        for (int i = 1; i <= 33; i++) list.append(" , Pick").append(i).append(',');
        var add = new PerkPicks(false, false, false, "", list.toString());
        var keep = new PerkPicks(false, false, false, list.toString(), "Pick32, Pick33");
        assertTrue(add.dim("Pick32"));
        assertFalse(add.dim("Pick33"));
        assertFalse(keep.dim("Pick32"));
        assertTrue(keep.dim("Pick33"));
    }
}
