package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.AIR_SECONDS;
import static io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.LOW_AIR;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.PlayerVitals;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AirAlertTest {
    private final List<Map<String, Object>> events = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private PlayerVitals player;
    private long life;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.empty(); }
            public Optional<PlayerVitals> vitals() { return Optional.ofNullable(player); }
        });
        game.services().triggers().listen(LOW_AIR.id(), events::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        // Every warning is a title and, unless switched off, one bell.
        int each = game.kernel().services().get(Settings.class).get(AirAlert.SOUND) ? 2 : 1;
        assertEquals(each * events.size(), game.alerts().size(), game.alerts().toString());
    }

    private void tick(int air, boolean underwater) {
        player = new PlayerVitals(20, 20, 0, air, 300, underwater, false, life);
        game.ticks(1);
    }

    private void fall(int start, int end) {
        for (int i = start; i >= end; i--) tick(i, true);
    }

    private void quiet() {
        assertSame(Element.EMPTY, AirAlert.line(values));
        assertTrue(values.get(AIR_SECONDS).isEmpty());
    }

    @Test
    void vanillaAndBriefRefillThenAnotherDive() {
        fall(300, 81);
        assertEquals(5L, values.get(AIR_SECONDS).orElseThrow());
        assertSame(Element.EMPTY, AirAlert.line(values));
        tick(80, true);
        assertNotSame(Element.EMPTY, AirAlert.line(values));
        assertEquals(List.of("title Air 4s", "sound BELL"), game.alerts());
        fall(79, 45);
        assertEquals(3L, values.get(AIR_SECONDS).orElseThrow());
        tick(120, true);
        quiet();
        fall(119, 60);
        tick(130, false);
        quiet();
        fall(129, 70);
        assertEquals(List.of(Map.of("seconds", 4L)), events);
        tick(250, false);
        fall(249, 80);
        assertEquals(2, events.size());
    }

    @Test
    void skippedTicksStretchBreathAndFlatAirExpires() {
        for (int i = 200; i > 40; i--) {
            tick(i, true);
            tick(i, true);
            if (i == 80) assertEquals(8L, values.get(AIR_SECONDS).orElseThrow());
        }
        assertTrue(events.isEmpty());
        tick(40, true);
        assertEquals(List.of(Map.of("seconds", 4L)), events);
        game.ticks(40);
        quiet();
    }

    @Test
    void warpUnderwaterAndFreshDiveElsewhere() {
        fall(180, 80);
        game.warp("mini2A", "foraging_2", "Apple", "00000000-0000-0000-0000-000000000001");
        quiet();
        fall(79, 40);
        tick(130, false);
        fall(129, 65);
        assertEquals(1, events.size());
        tick(300, false);
        fall(200, 80);
        assertEquals(2, events.size());
    }

    @Test
    void joinLowAndPlayerReplacementAreBaselines() {
        fall(60, 12);
        assertTrue(events.isEmpty());
        tick(300, false);
        fall(200, 100);
        life++;
        fall(50, 20);
        assertTrue(events.isEmpty());
        tick(0, true);
        quiet();
    }

    @Test
    void protectedAirMissingVitalsAndInvalidCapacity() {
        fall(150, 90);
        for (int i = 89; i > 20; i--) {
            player = new PlayerVitals(20, 20, 0, i, 300, true, true, 0);
            game.ticks(1);
        }
        quiet();
        fall(150, 90);
        player = null;
        game.ticks(1);
        quiet();
        player = new PlayerVitals(20, 20, 0, 1, 0, true);
        game.ticks(1);
        quiet();
        fall(60, 30);
        assertTrue(events.isEmpty());
    }

    @Test
    void fullDiveAtMaximumThreshold() {
        game.kernel().services().get(Settings.class).set(AirAlert.WARNING, 15L);
        fall(300, 280);
        assertEquals(List.of(Map.of("seconds", 15L)), events);
    }

    @Test
    void raisingThresholdShowsTimeWithoutAnnouncingOldState() {
        fall(200, 100);
        game.kernel().services().get(Settings.class).set(AirAlert.WARNING, 7L);
        fall(99, 60);
        assertNotSame(Element.EMPTY, AirAlert.line(values));
        assertTrue(events.isEmpty());
    }

    @Test
    void withoutTheBell() {
        game.kernel().services().get(Settings.class).set(AirAlert.SOUND, false);
        fall(200, 80);
        assertEquals(List.of("title Air 4s"), game.alerts());
    }

    @Test
    void settingChangesDuringDive() {
        var settings = game.kernel().services().get(Settings.class);
        fall(180, 90);
        settings.set(AirAlert.WARNING, 2L);
        fall(89, 41);
        assertTrue(events.isEmpty());
        tick(40, true);
        assertEquals(List.of(Map.of("seconds", 2L)), events);
        settings.set(AirAlert.WARNING, 1L);
        tick(39, true);
        assertSame(Element.EMPTY, AirAlert.line(values));
        fall(38, 15);
        assertEquals(1, events.size());
    }
}
