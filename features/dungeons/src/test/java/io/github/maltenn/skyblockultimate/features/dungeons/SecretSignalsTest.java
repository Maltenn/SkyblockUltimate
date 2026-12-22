package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SecretSignalsTest {
    private static final Vec3 P = new Vec3(0, 64, 0);
    private static final String CHEST = "minecraft:chest", LEVER = "minecraft:lever";
    private final SecretSignals s = new SecretSignals(0);

    @Test
    void holdAndLateRejection() {
        assertEquals(350, SecretSignals.holdMillis(List.of()));
        assertEquals(200, SecretSignals.holdMillis(List.of(10L)));
        assertEquals(800, SecretSignals.holdMillis(List.of(900L)));
        assertEquals(325, SecretSignals.holdMillis(List.of(200L, 10L, 900L, 100L)));
        assertTrue(s.click(CHEST, P, 2000).isEmpty());
        assertTrue(s.tick(2349).isEmpty());
        assertEquals(List.of(new SecretSignals.Chime("chest", false, P)), s.line("searched", 2351));
        s.click(CHEST, P, 2400);
        s.click(CHEST, P.add(1, 0, 0), 2500);
        assertTrue(s.tick(5000).isEmpty());
    }

    @Test
    void rejectionCancelsNewestAndAllowsRetry() {
        assertFalse(SecretChime.LOCKED.compiled().matcher("This chest has already been searched!").matches());
        s.click(CHEST, P, 2000);
        s.click(CHEST, P.add(2, 0, 0), 2010);
        s.line("searched", 2020);
        s.line("locked", 2030);
        assertTrue(s.tick(2500).isEmpty());
        s.click(CHEST, P, 2600);
        assertTrue(s.gained("SPIRIT_LEAP", 2700).getFirst().confirmed());
        assertTrue(s.tick(5000).isEmpty());
    }

    @Test
    void jingleAndDelayedLoot() {
        s.click("minecraft:trapped_chest", P, 2000);
        assertTrue(s.harp(P.add(3, 0, 0), 2100).isEmpty());
        assertEquals(List.of(new SecretSignals.Chime("trapped_chest", true, P)), s.harp(P, 2150));
        assertTrue(s.gained("DUNGEON_DECOY", 2600).isEmpty());
        s.click(CHEST, P.add(0, 1, 0), 3000);
        assertFalse(s.tick(3500).getFirst().confirmed());
        assertTrue(s.gained("DUNGEON_TRAP", 4200).isEmpty());
    }

    @Test
    void ownGains() {
        assertTrue(s.gained("SPIRIT_LEAP", 1999).isEmpty());
        assertTrue(s.gained("REVIVE_STONE", 2000).isEmpty());
        assertTrue(s.gained("STONE", 2000).isEmpty());
        assertTrue(s.gained("POTION", "Healing VII Splash Potion", 2000).isEmpty());
        for (String name : SecretSignals.POTION.examples()) {
            assertEquals("item", s.gained("POTION", name, 2000).getFirst().kind());
        }
        assertEquals("item", s.gained("DYE_SECRET", 2050).getFirst().kind());
        s.click(CHEST, P, 2100);
        assertTrue(s.gained("REVIVE_STONE", 2200).getFirst().confirmed());
    }

    @Test
    void headsAndGap() {
        assertEquals("essence", s.click("minecraft:player_wall_head", P, 2000).getFirst().kind());
        assertTrue(s.audible(2000));
        assertTrue(s.click("minecraft:player_head", P, 2050).isEmpty());
        assertEquals(1, s.click("minecraft:player_head", P.add(1, 0, 0), 2100).size());
        assertFalse(s.audible(2100));
        assertTrue(s.audible(2150));
    }

    @Test
    void leverModes() {
        s.click(LEVER, P, 2000);
        assertTrue(s.line("lever_opened", 3501).isEmpty());
        s.click(LEVER, P, 4000);
        assertEquals("lever", s.line("lever_opened", 5000).getFirst().kind());
        s.click(LEVER, P, 5100);
        assertTrue(s.line("lever_opened", 5200).isEmpty());
        Vec3 other = P.add(2, 0, 0);
        s.configure(350, "all");
        s.click(LEVER, other, 5300);
        s.line("lever_used", 5400);
        assertTrue(s.tick(6000).isEmpty());
        s.click(LEVER, other, 6100);
        assertEquals("lever", s.tick(6450).getFirst().kind());
        s.configure(350, "off");
        s.click(LEVER, P.add(3, 0, 0), 7000);
        assertTrue(s.line("lever_opened", 7100).isEmpty());
        assertTrue(s.tick(8000).isEmpty());
    }

    @Test
    void fallbackRequiresUnavailableBodies() {
        assertTrue(s.batDeath(P, .1f, P, Optional.of(List.of()), 2000).isEmpty());
        assertTrue(s.batDeath(P, .3f, P, Optional.empty(), 2000).isEmpty());
        assertTrue(s.batDeath(P, .1f, P.add(9, 0, 0), Optional.empty(), 2000).isEmpty());
        assertEquals(1, s.batDeath(P, .2f, P, Optional.empty(), 2000).size());
        assertTrue(s.batDeath(P, .1f, P, Optional.empty(), 2499).isEmpty());
    }
}
