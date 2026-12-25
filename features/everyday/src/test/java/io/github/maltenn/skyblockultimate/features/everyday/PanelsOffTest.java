package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The mayor and pet panels switched off: features of all modules still get what they read from them. */
class PanelsOffTest {
    private static final Instant NOW = Instant.parse("2026-12-22T12:00:00Z");
    private ReplayHarness game;
    private Values values;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> NOW, new GeneratedModule().modules().getFirst());
        values = game.kernel().services().get(Values.class);
        for (String panel : List.of("mayor", "pet")) {
            game.kernel().settings().set(Setting.toggle("everyday." + panel + ".enabled", true), false);
        }
        game.warp("mini1A", "hub", "Apple", "11111111-1111-1111-1111-111111111111");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private Optional<Boolean> perk(String id) {
        return values.get(ValueKey.of("mayor.perk." + id + ".active", Boolean.class));
    }

    @Test
    void theActivePerksAreKnown() {
        var term = Election.Term.at(NOW);
        game.election(Optional.of(new Election.Snapshot("Aatrox", "", List.of(new Election.Perk("SLASHED Pricing", "")),
                Optional.of(new Election.Minister("Diana", new Election.Perk("Mythological Ritual", ""))),
                term.year(), NOW, List.of(), term.open(NOW))));
        assertEquals(Optional.of(true), perk("slashed_pricing"));
        assertEquals(Optional.of(true), perk("mythological_ritual"));
        assertEquals(Optional.of(false), perk("turbo_minions"));
    }

    @Test
    void thePetIsKnownWithoutTheMaxLevelLine() {
        game.kernel().events().post(PetReading.identity("Griffin", 99, false));
        assertEquals(Optional.of("Griffin"), values.get(PetPanel.NAME));
        assertEquals(Optional.of(99L), values.get(PetPanel.LEVEL));
        assertEquals(List.of(), game.alerts());
    }
}
