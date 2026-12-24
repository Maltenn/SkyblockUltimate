package io.github.maltenn.skyblockultimate.domain.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.world.KillCredited;
import io.github.maltenn.skyblockultimate.api.world.KillCredited.Proof;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class KillCreditsTest {
    private final List<MobDied> deaths = new ArrayList<>();
    private final List<KillCredited> kills = new ArrayList<>();
    private MobState state;

    @BeforeEach
    void start() {
        var kernel = new Kernel(List.of(), (owner, during, error) -> { throw new AssertionError(error); });
        var catalog = new PatternCatalog();
        MobReader.register(catalog);
        state = new MobState(new MobReader(catalog), kernel.events());
        kernel.events().subscribe(Id.of("test"), MobDied.class, EventPriority.NORMAL, deaths::add);
        kernel.events().subscribe(Id.of("test"), KillCredited.class, EventPriority.NORMAL, kills::add);
        state.need();
    }

    private void read(SeenEntity... rows) {
        state.accept(new Facts.Entities("Me", 0, 64, 0, List.of(rows)));
    }

    private void alive(int id, double x) {
        read(new SeenEntity(id, SeenEntity.MOB, null, x, 64, 0, 0.6, 2.9),
                new SeenEntity(id + 1, SeenEntity.NAME_TAG, "[Lv55] Zealot 13,000/13,000❤", x, 67, 0, 0.5, 2));
    }

    private static SeenEntity dead(int id, double x) {
        return new SeenEntity(id, SeenEntity.DEAD, null, x, 64, 0, 0, 0);
    }

    private static SeenEntity player(double x) {
        return new SeenEntity(90, SeenEntity.PLAYER, null, x, 64, 0, 0.6, 1.8);
    }

    @Test
    void aMobYouHitIsYoursAtOnceAndOnlyOnce() {
        alive(1, 3);
        state.attacked(1);
        read(dead(1, 3), player(3.5));
        assertTrue(deaths.getFirst().hitByPlayerRecently());
        assertEquals(Proof.HIT, kills.getFirst().proof());
        state.combatXpShown();
        read(dead(1, 3));
        state.combatXpShown();
        assertEquals(1, kills.size());
        // The same id again is another mob.
        alive(1, 3);
        read(dead(1, 3), player(3.5));
        assertFalse(deaths.getLast().hitByPlayerRecently());
        assertEquals(1, kills.size());
    }

    @Test
    void anOldHitIsForgotten() {
        alive(1, 3);
        state.attacked(1);
        for (int i = 0; i < KillCredits.HIT_READS - 1; i++) alive(1, 3);
        read(dead(1, 3));
        assertTrue(deaths.getLast().hitByPlayerRecently());
        alive(3, 3);
        state.attacked(3);
        for (int i = 0; i < KillCredits.HIT_READS; i++) alive(3, 3);
        read(dead(3, 3));
        assertFalse(deaths.getLast().hitByPlayerRecently());
    }

    @Test
    void combatXpCreditsABowKillWithinHalfASecond() {
        alive(1, 30);
        read(dead(1, 30), player(70));
        assertFalse(deaths.getFirst().hitByPlayerRecently());
        assertTrue(kills.isEmpty());
        read();
        read();
        read();
        state.combatXpShown();
        assertEquals(Proof.COMBAT_XP, kills.getFirst().proof());
        assertEquals(1, kills.getFirst().death().id());
        // Too late.
        alive(3, 30);
        for (int i = 0; i < 4; i++) read(dead(3, 30));
        read();
        state.combatXpShown();
        assertEquals(1, kills.size());
    }

    @Test
    void combatXpOnScreenJustBeforeTheReadCountsToo() {
        alive(1, 10);
        state.combatXpShown();
        read(dead(1, 10));
        assertEquals(1, kills.size());
        alive(3, 10);
        read(dead(3, 10));
        assertEquals(1, kills.size());
    }

    @Test
    void someoneElsesKillsStayTheirs() {
        // Recorded on 2026-12-17: Bruisers 25.8 blocks away died to a player 9 blocks from them.
        alive(1, 25.8);
        read(dead(1, 25.8), player(34.8));
        state.combatXpShown();
        // Nobody else in sight, but far out of reach.
        read();
        read();
        alive(3, 102.6);
        read(dead(3, 102.6));
        state.combatXpShown();
        assertEquals(2, deaths.size());
        assertTrue(kills.isEmpty());
    }

    /** Goblins, Outlaws and Barbarians have a player's body. One beside the dead one is no player who killed it. */
    @Test
    void aMobWithAPlayersShapeTakesNoCredit() {
        var goblin = new SeenEntity(90, SeenEntity.PLAYER, null, 12, 64, 0, 0.6, 1.8);
        var tag = new SeenEntity(91, SeenEntity.NAME_TAG, "[Lv25] Goblin 800/800❤", 12, 66, 0, 0.5, 2);
        alive(1, 10);
        read(dead(1, 10), goblin, tag);
        state.combatXpShown();
        assertEquals(1, kills.size());
    }

    @Test
    void aNewWorldForgetsHitsAndWaitingDeaths() {
        alive(1, 5);
        read(dead(1, 5));
        state.attacked(7);
        state.clear();
        alive(7, 5);
        state.combatXpShown();
        read();
        read();
        read(dead(7, 5));
        assertTrue(kills.isEmpty());
    }
}
