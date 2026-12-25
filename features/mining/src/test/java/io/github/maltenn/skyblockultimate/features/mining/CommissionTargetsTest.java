package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class CommissionTargetsTest {
    static Mob mob(int id, String name, boolean boss, boolean owned, boolean body) {
        Vec3 feet = new Vec3(id, 70, 0);
        return new Mob(id, name, OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(), boss,
                Optional.empty(), owned, List.of(), feet, body ? Optional.of(Box.around(feet, 1, 2)) : Optional.empty());
    }

    private boolean matches(String commission, String name) {
        var open = CommissionTargets.open(List.of(commission + ": 40%"));
        assertEquals("mob", open.getFirst().kind());
        return CommissionTargets.match(open, mob(1, name, false, false, true)).isPresent();
    }

    @Test
    void plainTreasuriteBossDoesNotCountAsMember() {
        Mob boss = new Mob(1, "Team Treasurite", OptionalInt.empty(), OptionalLong.empty(),
                OptionalLong.of(1_000_000), true, Optional.empty(), false, List.of(), new Vec3(0, 0, 0), Optional.empty());
        var open = CommissionTargets.open(List.of("Team Treasurite Member Slayer: 0%", "Corleone Slayer: 0%"));
        assertEquals("Corleone Slayer", CommissionTargets.match(open, boss).orElseThrow().commission());
        var renamed = CommissionTargets.open(List.of("Team Treasurite Member Slayer: 0%", "Boss Corleone Slayer: 0%"));
        assertEquals("Boss Corleone Slayer", CommissionTargets.match(renamed, boss).orElseThrow().commission());
    }

    @Test
    void powderIsNoMithrilBlock() {
        var target = CommissionTargets.open(List.of("2x Mithril Powder Collector: 10%")).getFirst();
        assertEquals("Mithril Powder", target.rule().label());
        assertEquals("", target.area());
    }

    @Test
    void goblinsAndRaid() {
        assertTrue(matches("Goblin Slayer", "Goblin"));
        assertTrue(matches("goblin slayer", "WEAKLING"));
        assertFalse(matches("Goblin Slayer", "Golden Goblin"));
        assertTrue(matches("Golden Goblin Slayer", "Golden Goblin"));
        assertFalse(matches("Golden Goblin Slayer", "Goblin"));
        assertFalse(matches("Golden Goblin Slayer", "Weakling"));
        assertTrue(matches("Goblin Raid Slayer", "Goblin"));
        // Its name since 0.24.3. "Goblin" alone still does not count.
        assertTrue(matches("Elusive Goblin Slayer", "Golden Goblin"));
        assertTrue(matches("Elusive Goblin Slayer", "Diamond Goblin"));
        assertFalse(matches("Elusive Goblin Slayer", "Goblin"));
        assertFalse(matches("Goblin Slayer", "Diamond Goblin"));
        assertTrue(matches("Raid", "Goblin"));
    }

    @Test
    void distinctTreasuriteTargetsAndAlternateTags() {
        assertTrue(matches("Team Treasurite Member Slayer", "Team Treasurite Member"));
        assertFalse(matches("Team Treasurite Member Slayer", "Team Treasurite Boss Corleone"));
        assertTrue(matches("Corleone Slayer", "Boss Corleone"));
        assertFalse(matches("Corleone Slayer", "Team Treasurite Member"));
        assertTrue(matches("Star Sentry Puncher", "Crystal Sentry"));
        assertTrue(matches("Ice Walker Slayer", "Glacite Walker"));
        assertTrue(matches("Glacite Walker Slayer", "Ice Walker"));
        assertTrue(matches("Treasure Hoarder Puncher", "Treasuer Hunter"));
        for (String name : List.of("Sludge", "Yog", "Thyst", "Automaton")) {
            assertTrue(matches(name + " Slayer", name));
        }
    }

    @Test
    void keepsAreasAndUnknownsButDropsCompletedAndInvalidLines() {
        var open = CommissionTargets.open(List.of("Royal Mines Titanium: 10%", "Goblin Slayer: DONE",
                "Ruby Gemstone Collector: 0.2%", "Ice Walker Slayer: 100.0%", "Mystery: 35%",
                "Bad: .%", "Glacite Miner: 20%", "Mithril Miner: 150%"));
        assertEquals(4, open.size());
        assertEquals("block", open.getFirst().kind());
        assertEquals("Royal Mines", open.getFirst().area());
        assertEquals("Titanium (Royal Mines)", open.getFirst().label());
        assertEquals("Ruby", open.get(1).label());
        assertTrue(open.get(2).unknown());
        assertEquals("Glacite", open.getLast().label());
        assertTrue(CommissionTargets.match(open, mob(1, "Mystery", false, false, true)).isEmpty());
    }
}
