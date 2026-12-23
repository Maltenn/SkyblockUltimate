package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.IN_WATER;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class InWaterTest {
    private ReplayHarness game;
    private boolean water;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, new ModuleDescriptor(module.id(),
                module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("everyday.in_water"))).toList()));
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.empty(); }
            public boolean inWater() { return water; }
        });
        warp("dynamic", 1);
    }

    @AfterEach
    void quiet() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(game.said().isEmpty(), game.said().toString());
        assertTrue(game.alerts().isEmpty(), game.alerts().toString());
    }

    private void warp(String mode, int profile) {
        game.warp("mini" + profile, mode, profile == 1 ? "Apple" : "Pear",
                "00000000-0000-0000-0000-00000000000" + profile);
        game.ticks(2);
    }

    private void sidebar(String... lines) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), Arrays.stream(lines).map(GameText::of).toList()));
        game.ticks(2);
    }

    private void water(boolean in) {
        water = in;
        game.ticks(2);
    }

    private Optional<Boolean> value() {
        return game.session().values().get(IN_WATER);
    }

    private boolean chip() {
        var widget = game.hud().widget(Id.of("everyday.in_water"));
        boolean shown = widget.content().apply(game.session().values()) != Element.EMPTY;
        assertEquals(shown, widget.happening().test(game.session().values()));
        return shown;
    }

    @Test
    void entersAndLeavesOnAStrandedProfile() {
        sidebar("☀ Stranded");
        assertEquals(Optional.of(false), value());
        assertFalse(chip());
        water(true);
        assertEquals(Optional.of(true), value());
        assertTrue(chip());
        water(false);
        assertEquals(Optional.of(false), value());
        assertFalse(chip());
    }

    @Test
    void valueOnlyUpdatesOnChange() {
        var seen = new ArrayList<Optional<Boolean>>();
        try (var _ = game.session().values().observe(IN_WATER, seen::add)) {
            game.ticks(40);
            water(true);
            game.ticks(40);
            water(false);
            game.ticks(40);
        }
        assertEquals(List.of(Optional.of(true), Optional.of(false)), seen);
    }

    @ParameterizedTest
    @ValueSource(strings = {"♲ Ironman", "Ⓑ Bingo", "Purse: 950"})
    void otherProfilesOnlyGetTheValue(String line) {
        sidebar(line);
        water(true);
        assertEquals(Optional.of(true), value());
        assertFalse(chip());
    }

    @Test
    void warpKeepsTheProfileTypeAndReadsWaterAgain() {
        sidebar("☀ Stranded");
        water(true);
        warp("hub", 1);
        assertTrue(game.session().values().get(SkyblockValues.PROFILE_MODE).isEmpty());
        assertEquals(Optional.of(true), value());
        assertTrue(chip());
        water = false;
        warp("foraging_2", 1);
        assertEquals(Optional.of(false), value());
        assertFalse(chip());
        water(true);
        assertTrue(chip());
    }

    @Test
    void anotherProfileDoesNotInheritStranded() {
        sidebar("☀ Stranded");
        water(true);
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "dynamic", null));
        game.ticks(2);
        assertFalse(chip(), "the profile is not known yet");
        warp("dynamic", 2);
        assertEquals(Optional.of(true), value());
        assertFalse(chip());
        sidebar("☀ Stranded");
        assertTrue(chip());
    }

    @Test
    void theChipWaitsInTheEditorAndTheSwitchEndsBoth() {
        assertFalse(game.hud().widget(Id.of("everyday.in_water")).shownByDefault());
        water(true);
        game.kernel().settings().set(Setting.toggle("everyday.in_water.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(value().isEmpty());
    }
}
