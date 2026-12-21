package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.PlayerVitals;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class HealingMelonStateTest {
    private static Optional<PlayerVitals> vitals(float hp, float max) {
        return Optional.of(new PlayerVitals(hp, max, 8, 300, 300, false));
    }

    @Test
    void boundariesAndMissingPlayer() {
        var empty = HealingMelonState.EMPTY;
        var low = empty.read(vitals(8, 21), 4, 0, 0);
        assertEquals(4, low.hearts());
        assertEquals(10.5, low.max());
        assertTrue(low.low() && low.alert());
        assertFalse(empty.read(vitals(9, 20), 4, 0, 0).low());
        assertFalse(empty.read(vitals(20, 20), 12, 0, 0).low());
        assertSame(empty, low.read(vitals(0, 20), 4, 0, 0));
        assertSame(empty, low.read(vitals(1, 0), 4, 0, 0));
        assertSame(empty, low.read(Optional.empty(), 4, 0, 0));
        assertTrue(empty.read(vitals(20, 20), 4, 0, 0).read(vitals(6, 20), 4, 0, 0).dip());
    }

    @Test
    void halfHeartFlickerDoesNotRearm() {
        var state = HealingMelonState.EMPTY;
        int alerts = 0;
        // Vanilla hp, cumulative alerts, recovery edge.
        for (int[] row : new int[][]{{8,1,0}, {9,1,0}, {7,1,0}, {10,1,1}, {10,1,0}, {8,2,0}}) {
            state = state.read(vitals(row[0], 20), 4, 0, 0);
            if (state.alert()) alerts++;
            assertEquals(row[1], alerts);
            assertEquals(row[2] == 1, state.recovered());
        }
    }

    @Test
    void remindersNeverStartAnotherDip() {
        var first = HealingMelonState.EMPTY.read(vitals(8, 20), 4, 5, 100);
        assertFalse(first.read(vitals(8, 20), 4, 0, 60000).alert());
        assertFalse(first.read(vitals(8, 20), 4, 5, 5099).alert());
        var repeat = first.read(vitals(8, 20), 4, 5, 5100);
        assertTrue(repeat.alert());
        assertFalse(repeat.dip());
        assertFalse(repeat.read(vitals(9, 20), 4, 5, 10100).alert());
    }

    @Test
    void scopes() {
        String quest = "Riftstalker Bloodfiend III";
        String castle = "Stillgore Château";
        assertTrue(HealingMelonState.inScope("rift", "", ""));
        assertTrue(HealingMelonState.inScope("rift", quest, castle));
        assertTrue(HealingMelonState.inScope("quest", quest, ""));
        assertFalse(HealingMelonState.inScope("quest", "Revenant Horror I", castle));
        assertTrue(HealingMelonState.inScope("chateau", "", castle));
        assertTrue(HealingMelonState.inScope("chateau", quest, "Oubliette"));
        assertFalse(HealingMelonState.inScope("chateau", quest, "Graveyard"));
    }
}
