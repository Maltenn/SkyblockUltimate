package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Candidate;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Minister;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Perk;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Snapshot;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Term;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ForgeTimingTest {
    private static final String ID = "00000000-0000-0000-0000-000000000001";
    private static final Perk MOLTEN = new Perk("Molten Forge", "");
    private final Term term = Term.at(Instant.parse("2026-12-20T00:00:00Z"));
    private Instant now = term.end().minusSeconds(60 * 3600);
    private ReplayHarness game;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        warp("mining_3");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void warp(String island) {
        game.warp("mini1", island, "Apple", ID);
        game.ticks(200);
    }

    private void left(long seconds) {
        now = term.end().minusSeconds(seconds);
        game.ticks(200);
    }

    private void tab(String... rows) {
        var all = new ArrayList<>(List.of("               Info", "Area: Dwarven Mines", "Forges:"));
        all.addAll(List.of(rows));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, all.stream().map(GameText::of).toList()));
    }

    private void election(List<Perk> mayor, Optional<Minister> minister, long cole, long paul) {
        game.election(Optional.of(new Snapshot("Mayor", "", mayor, minister, term.year(), now, List.of(
                new Candidate("Cole", "", List.of(MOLTEN), cole), new Candidate("Paul", "", List.of(), paul)), true)));
    }

    private List<String> said() {
        return game.said().stream().filter(s -> s.startsWith("mining.forge_timing")).toList();
    }

    @Test
    void lastCallOnAnyIslandOncePerTerm() {
        election(List.of(MOLTEN), Optional.empty(), 0, 0);
        tab(" 1) Mole: 4d 20h", " 2) EMPTY", " 3) LOCKED");
        left(4 * 3600);
        assertEquals(List.of(), said());
        warp("hub");
        left(3 * 3600);
        assertEquals(1, said().size());
        assertTrue(said().getFirst().contains("Forge bonus ends in 3h 00m · 1 slot open"), said().toString());
        warp("dynamic");
        left(1800);
        assertEquals(1, said().size());
    }

    @Test
    void aMinisterCountsAndLockedOrBusySlotsDoNot() {
        election(List.of(), Optional.of(new Minister("Cole", MOLTEN)), 0, 0);
        tab(" 1) Mole: 4d 20h", " 2) LOCKED");
        left(2 * 3600);
        assertEquals(List.of(), said());
        tab(" 1) Mole: 2d 20h", " 2) EMPTY");
        left(3600);
        assertEquals(1, said().size());
    }

    @Test
    void aMinisterWhoLeadsTheNextVoteMayStay() {
        election(List.of(), Optional.of(new Minister("Cole", MOLTEN)), 9, 1);
        tab(" 1) Mole: 2d 20h", " 2) EMPTY");
        left(3600);
        assertTrue(said().getFirst().contains("Forge bonus may end in 1h 00m"), said().toString());
    }

    @Test
    void anotherProfileHasItsOwnSlots() {
        election(List.of(MOLTEN), Optional.empty(), 0, 0);
        tab(" 1) Mole: 4d 20h", " 2) EMPTY");
        game.warp("mini2", "mining_3", "Banana", "00000000-0000-0000-0000-000000000002");
        left(3600);
        assertEquals(List.of(), said());
        warp("hub");
        left(3000);
        assertEquals(1, said().size());
    }

    @Test
    void shortJobsAreNotWorthAWord() {
        election(List.of(MOLTEN), Optional.empty(), 0, 0);
        tab(" 1) Bejeweled Handle: 30s", " 2) EMPTY");
        left(3600);
        assertEquals(List.of(), said());
    }

    @Test
    void waitingIsNamedOnlyWhenItPays() {
        election(List.of(), Optional.empty(), 9, 1);
        tab(" 1) Mole: 2d 20h", " 2) EMPTY");
        left(20 * 3600);
        assertEquals(List.of(), said(), "a 68 h job gains 17 h at most");
        left(10 * 3600);
        assertEquals(1, said().size());
        assertTrue(said().getFirst().contains("If Cole wins in 10h 00m, Forge jobs over 1d 16h are done sooner"),
                said().toString());
        warp("mining_3");
        tab(" 1) Mole: 2d 20h", " 2) EMPTY");
        left(9 * 3600);
        assertEquals(1, said().size());
    }

    @Test
    void waitingNeedsColeInTheLead() {
        election(List.of(), Optional.empty(), 1, 9);
        tab(" 1) Mole: 2d 20h", " 2) EMPTY");
        left(10 * 3600);
        assertEquals(List.of(), said());
    }

    @Test
    void jerrysBorrowedPerkEndsWithHisStep() {
        election(List.of(new Perk("Perkpocalypse", "")), Optional.empty(), 0, 0);
        tab(" 1) Mole: 4d 20h", " 2) EMPTY");
        var values = game.session().values();
        try (var perk = values.publish(ValueKey.of("mayor.perk.molten_forge.active", Boolean.class));
                var seconds = values.publish(ValueKey.of("mayor.jerry_seconds", Long.class))) {
            perk.set(true);
            seconds.set(5 * 3600L);
            game.ticks(200);
            assertEquals(List.of(), said());
            seconds.set(2 * 3600L);
            game.ticks(200);
            assertTrue(said().getFirst().contains("ends in 2h 00m"), said().toString());
        }
    }
}
