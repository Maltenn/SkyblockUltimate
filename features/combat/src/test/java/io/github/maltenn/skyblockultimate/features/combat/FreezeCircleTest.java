package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.combat.FreezeCircle.Candidate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class FreezeCircleTest {
    private final FreezeCircle circle = new FreezeCircle();
    private final Vec3 feet = new Vec3(0, 64, 0);
    private final Candidate zombie = new Candidate(1, "Zombie", feet.add(4.9, 0, 0));

    @BeforeEach
    void cast() {
        circle.configure(5000, 10000, 5, 5, 5000);
        circle.immune(Set.of("manticore"));
        assertTrue(circle.click(feet, 0, 0));
    }

    @Test
    void onlyThoseInsideAtImpactFreeze() {
        assertTrue(circle.pending());
        assertEquals(5000, circle.impactIn(0));
        assertFalse(circle.click(feet, 100, 0));
        assertTrue(circle.confirm(1500, 1500));
        assertFalse(circle.confirm(1500, 1500));
        circle.observe(List.of(zombie, new Candidate(2, "Bat", feet.add(0, 0, 5.1)),
                new Candidate(3, "Bat", feet.add(0, 5.1, 0)), new Candidate(4, "Manticore", feet),
                new Candidate(6, "Empyrean Manticore", feet), new Candidate(7, "aCorrupted Manticorea", feet),
                new Candidate(5, "Guardian", feet.add(3, -5, 4))), 4000);
        assertEquals(Set.of(1, 5), circle.insideNow());
        circle.observe(List.of(zombie), 5100);
        assertFalse(circle.pending());
        assertFalse(circle.click(feet, 6000, 10000));
        assertEquals(Map.of(1, 15000L), circle.frozen());
        assertEquals(9900, circle.soonest(5100));
        assertEquals(new FreezeCircle.Landing(1, 5000), circle.landed().orElseThrow());
        assertTrue(circle.landed().isEmpty());
        assertTrue(circle.ending(9999).isEmpty());
        assertEquals(Set.of(1), circle.ending(10000));
        assertTrue(circle.ending(10001).isEmpty());
        circle.observe(List.of(zombie), 15000);
        assertFalse(circle.busy());
    }

    @Test
    void refreezeRestartsDeadlineAndReminder() {
        circle.observe(List.of(zombie), 5000);
        assertTrue(circle.click(feet, 6000, 6000));
        circle.observe(List.of(zombie), 10000);
        assertEquals(Set.of(1), circle.ending(10000));
        circle.observe(List.of(zombie), 11000);
        assertEquals(10000, circle.frozenLeft(1, 11000));
        assertEquals(Set.of(1), circle.ending(16000));
        circle.clear();
        assertFalse(circle.busy());
        assertTrue(circle.landed().isEmpty());
        assertTrue(circle.frozen().isEmpty());
        assertFalse(circle.confirmed());
        assertEquals(0, circle.lastCaught());
    }

    @Test
    void toleratesBriefDisappearanceAndDisabledReminder() {
        circle.configure(5000, 10000, 5, 5, 0);
        circle.observe(List.of(zombie), 5000);
        assertTrue(circle.ending(10000).isEmpty());
        circle.observe(List.of(), 6000);
        assertTrue(circle.busy());
        circle.observe(List.of(), 6001);
        assertFalse(circle.busy());
    }

    @Test
    void lateConfirmationAndLiveSettings() {
        assertFalse(circle.confirm(1501, 1500));
        assertFalse(circle.confirmed());
        circle.configure(4000, 10000, 3, 5, 5000);
        circle.observe(List.of(zombie), 4000);
        assertEquals(new FreezeCircle.Landing(0, 4000), circle.landed().orElseThrow());
        assertFalse(circle.busy());
    }
}
