package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.ExtraStats.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.PlayerVitals;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.OptionalDouble;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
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

class ExtraStatsTest {
    private OptionalDouble speed = OptionalDouble.empty();
    private PlayerVitals player = new PlayerVitals(20, 20, 0, 300, 300, false);
    private ReplayHarness game;
    private Settings settings;
    private Values values;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().services().get(Settings.class);
        values = game.kernel().services().get(Values.class);
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.empty(); }
            public OptionalDouble walkSpeed() { return speed; }
            public Optional<PlayerVitals> vitals() { return Optional.of(player); }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "crimson_isle", null));
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void bar(String line) {
        game.accept(new Facts.Chat(GameText.of(line), true));
    }

    private void tab(String line) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                List.of(GameText.of("Info"), GameText.of("Stats:"), GameText.of(" " + line))));
    }

    private List<Map<String, Object>> listen(String name) {
        List<Map<String, Object>> events = new ArrayList<>();
        game.services().triggers().listen(Id.of("extra_stats." + name), events::add);
        return events;
    }

    private void air(int ticks, boolean underwater) {
        player = new PlayerVitals(20, 20, 0, ticks, 300, underwater);
        game.ticks(5);
    }

    @Test
    void unchangedPollStillRespondsToCapAndIsland() {
        game.ticks(10);
        assertEquals(400L, values.get(SPEED_CAP).orElseThrow());
        settings.set(CAP, 525L);
        assertEquals(525L, values.get(SPEED_CAP).orElseThrow());
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "rift", null));
        game.ticks(10);
        assertTrue(values.get(ABSORPTION).isEmpty());
        game.accept(new Facts.Location("mini3", "SKYBLOCK", null, "hub", null));
        assertEquals(0L, values.get(ABSORPTION).orElseThrow());
    }

    @Test
    void speedFallbackAndDisplaySwitch() {
        settings.set(SPEED_ALWAYS, true);
        assertSame(Element.EMPTY, ExtraStatsCard.content(values));
        tab("Speed: ✦319");
        assertEquals(319, values.get(SPEED).orElseThrow());
        speed = OptionalDouble.of(327);
        game.ticks(5);
        assertEquals(327, values.get(ExtraStatsCard.CARD).orElseThrow().speed().orElseThrow());
        assertNotSame(Element.EMPTY, ExtraStatsCard.content(values));
        settings.set(SHOW_SPEED, false);
        assertSame(Element.EMPTY, ExtraStatsCard.content(values));
        assertEquals(327, values.get(SPEED).orElseThrow());
        speed = OptionalDouble.empty();
        game.ticks(5);
        assertEquals(319, values.get(SPEED).orElseThrow());
    }

    @Test
    void speedAloneKeepsTheHudEmptyByDefault() {
        speed = OptionalDouble.of(327);
        game.ticks(5);
        assertEquals(327, values.get(SPEED).orElseThrow());
        assertSame(Element.EMPTY, ExtraStatsCard.content(values));
        air(200, true);
        assertEquals(327, values.get(ExtraStatsCard.CARD).orElseThrow().speed().orElseThrow());
        air(300, false);
        assertSame(Element.EMPTY, ExtraStatsCard.content(values));
        settings.set(SPEED_ALWAYS, true);
        assertNotSame(Element.EMPTY, ExtraStatsCard.content(values));
    }

    @Test
    void speedPatternRejectsOtherStats() {
        for (String line : List.of("Mining Speed: ⸕1,234", "Fishing Speed: +30", "Attack Speed: 45",
                "Bonus Attack Speed: 45")) {
            assertFalse(ExtraStatPatterns.SPEED.compiled().matcher(line).matches());
        }
    }

    @Test
    void fallbackDoesNotAnnounceTheFirstLowReadingAfterRespawnOrWarp() {
        player = new PlayerVitals(20, 20, 0, 50, 300, true, false, 2);
        game.ticks(5);
        game.warp("mini2A", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        game.ticks(5);
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void measuredWarningOwnsTheDiveEvenWhileGatheringSamples() {
        try (var low = values.publish(SkyblockValues.LOW_AIR);
             var seconds = values.publish(SkyblockValues.AIR_SECONDS)) {
            low.set(false);
            air(60, true);
            seconds.set(6L);
            air(55, true);
            assertTrue(values.get(ExtraStatsCard.CARD).orElseThrow().measured());
            assertTrue(ExtraStatsCard.content(values).toString().contains("6s left"));
            settings.set(MEASURED, false);
            assertFalse(ExtraStatsCard.content(values).toString().contains("6s left"));
            assertTrue(game.alerts().isEmpty());
            air(300, false);
        }
        air(60, true);
        assertEquals(2, game.alerts().size());
    }

    @Test
    void diveRequiresFullRefill() {
        var low = listen("low_air");
        air(300, false);
        assertTrue(values.get(AIR_TENTHS).isEmpty());
        air(300, true);
        assertTrue(values.get(ExtraStatsCard.CARD).isPresent());
        air(61, true);
        assertTrue(game.alerts().isEmpty());
        air(60, true);
        assertEquals(List.of("title Air: 3s left", "sound PING"), game.alerts());
        air(45, true);
        air(200, false);
        assertTrue(values.get(ExtraStatsCard.CARD).isPresent());
        air(50, true);
        assertEquals(List.of(Map.of("tenths", 30L)), low);
        assertEquals(2, game.alerts().size());
        air(300, false);
        assertSame(Element.EMPTY, ExtraStatsCard.content(values));
        settings.set(AIR_SOUND, false);
        air(40, true);
        assertEquals(2, low.size());
        assertEquals(3, game.alerts().size());
        air(300, false);
        settings.set(AIR_ALERT, false);
        air(30, true);
        assertEquals(3, game.alerts().size());
    }

    @Test
    void vitalityThresholdAndWithdrawal() {
        var low = listen("vitality_low");
        bar("40/100\uE028");
        assertEquals(40, values.get(VITALITY_PERCENT).orElseThrow());
        assertEquals(40, values.get(ExtraStatsCard.CARD).orElseThrow().vitality().orElseThrow());
        assertTrue(game.alerts().isEmpty());
        bar("85/100\uE028");
        settings.set(VITALITY_ALERT, 40L);
        bar("40/100\uE028");
        bar("49/100\uE028");
        bar("39/100\uE028");
        assertEquals(List.of("title Vitality 40%"), game.alerts());
        assertEquals(1, low.size());
        bar("50/100\uE028");
        bar("38/100\uE028");
        assertEquals(2, low.size());
        for (int i = 0; i < 3; i++) bar("548/548✎");
        assertTrue(values.get(VITALITY_PERCENT).isEmpty());
        assertSame(Element.EMPTY, ExtraStatsCard.content(values));
        bar("0/100\uE028");
        assertEquals(3, low.size());
    }

    @Test
    void absorptionAndLeavingSkyBlock() {
        var gains = listen("absorption_gained");
        bar("1605/1305❤");
        assertEquals(300, values.get(ABSORPTION).orElseThrow());
        bar("1505/1305❤");
        game.ticks(5);
        assertEquals(List.of(Map.of("amount", 300L)), gains);
        game.accept(new Facts.Location("mini2A", "SKYBLOCK", null, "rift", null));
        bar("1605/1305❤");
        assertTrue(values.get(ABSORPTION).isEmpty());
        assertSame(Element.EMPTY, ExtraStatsCard.content(values));
        game.accept(new Facts.Location("lobby", "LOBBY", null, null, null));
        speed = OptionalDouble.of(300);
        air(30, true);
        for (var key : List.of(SPEED, SPEED_CAP, AIR_TENTHS, AIR_PERCENT, VITALITY_PERCENT, ABSORPTION,
                ExtraStatsCard.CARD)) assertTrue(values.get(key).isEmpty());
        assertTrue(game.alerts().isEmpty());
    }
}
