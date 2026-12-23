package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DeployablesTest {
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private List<String> lines;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        lines = Lines.of(game);
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        settings.set(Deployables.WARN_TITLE, true);
        settings.set(Deployables.WARN_SOUND, true);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("hub");
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, island, null));
    }

    private void read(double x, SeenEntity... stands) {
        game.accept(new Facts.Entities("Me", x, 64, 0, List.of(stands)));
    }

    private static SeenEntity tag(int id, String text) {
        return new SeenEntity(id, "name_tag", text, 0, 64, 0, 1, 2);
    }

    private static SeenEntity head(int id, String name, Long age) {
        return new SeenEntity(id, "head", name, 0, 64, 0, 1, 2, age);
    }

    private void advance(int seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private List<Map<String, Object>> listen(String event) {
        var result = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("deployable." + event), result::add);
        return result;
    }

    @Test
    void firstSightOwnershipAndOneWarningAtThreshold() {
        var placed = listen("placed");
        var warning = listen("expiring");
        read(4, tag(1, "Radiant 29s"));
        assertEquals("Radiant", values.get(Deployables.ORB).orElseThrow());
        assertEquals(29L, values.get(Deployables.ORB_SECONDS).orElseThrow());
        advance(18);
        assertEquals(11L, values.get(Deployables.SOONEST_SECONDS).orElseThrow());
        assertTrue(warning.isEmpty());
        advance(1);
        read(4, tag(1, "Radiant 10s"));
        advance(1);
        assertEquals(1, warning.size());
        assertEquals(10L, warning.getFirst().get("seconds"));
        assertEquals(List.of("title Radiant ends in 10s", "sound WARNING"), game.alerts());
        read(1, tag(2, "Radiant 15s"));
        advance(5);
        assertEquals(1, warning.size());
        assertEquals(false, placed.getLast().get("own"));
        settings.set(Deployables.WARN_OTHERS, true);
        advance(1);
        advance(1);
        assertEquals(2, warning.size());
        assertEquals(false, warning.getLast().get("own"));
    }

    @Test
    void firstTimerAfterHeadLearnsOnlyOnceAndRespectsAlertSwitches() {
        var body = head(5, "RADIANT_POWER_ORB", null);
        settings.set(Deployables.WARN_TITLE, false);
        settings.set(Deployables.WARN_SOUND, false);
        var warnings = listen("expiring");
        read(0, body);
        read(0, body, tag(8, "Radiant 30s"));
        read(0, body, tag(8, "Radiant 29s"));
        assertEquals(1, game.services().trackers().tracker(Deployables.TRACKER).total("orb"));
        advance(19);
        assertEquals(1, warnings.size());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void ownerLineOverridesProximity() {
        var placed = listen("placed");
        read(1, tag(1, "Radiant 30s"), tag(2, "Alex's"));
        read(9, tag(3, "Overflux 17s"), tag(4, "Me's"));
        assertEquals(false, placed.getFirst().get("own"));
        assertEquals(true, placed.getLast().get("own"));
    }

    @Test
    void leavingRangeDebouncesAndReentryClears() {
        var left = listen("left_range");
        read(0, tag(1, "Radiant 30s"));
        read(19, tag(1, "Radiant 29s"));
        assertEquals("Radiant", values.get(Deployables.OUT_OF_RANGE).orElseThrow());
        assertTrue(values.get(Deployables.ORB).isEmpty());
        advance(1);
        assertTrue(left.isEmpty());
        advance(1);
        assertEquals(1, left.size());
        assertEquals(19.0, left.getFirst().get("distance"));
        read(18, tag(1, "Radiant 27s"));
        assertTrue(values.get(Deployables.OUT_OF_RANGE).isEmpty());
        read(22, tag(1, "Radiant 26s"));
        advance(3);
        assertEquals(1, left.size());
        assertEquals(List.of("Out of Radiant range"), lines);
    }

    @Test
    void missingTagDoesNotRestartTheOrbOrLoseTheRangeWarning() {
        var placed = listen("placed");
        var left = listen("left_range");
        var expired = listen("expired");
        var body = head(8, "RADIANT_POWER_ORB", 0L);
        read(0, tag(1, "Radiant 30s"), body);
        read(20, body);
        advance(1);
        read(50);
        advance(1);
        assertEquals(1, left.size());
        read(3, tag(2, "Radiant 28s"), body);
        assertEquals(1, placed.size());
        assertTrue(expired.isEmpty());
        assertEquals(28L, values.get(Deployables.SOONEST_SECONDS).orElseThrow());
    }

    @Test
    void handoverAndWorldChanges() {
        var expired = listen("expired");
        read(0, tag(1, "Radiant 30s"), tag(2, "Plasmaflux 3s"), head(3, "SOS_FLARE", 1000L));
        assertEquals("Plasmaflux 3s · SOS Flare 2m 10s", values.get(Deployables.ACTIVE).orElseThrow());
        assertTrue(values.get(Deployables.SOONEST_SECONDS).isEmpty());
        advance(3);
        assertEquals("Radiant", values.get(Deployables.ORB).orElseThrow());
        assertEquals(27L, values.get(Deployables.SOONEST_SECONDS).orElseThrow());
        advance(1);
        assertEquals(1, expired.size());
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        assertTrue(values.get(Deployables.ACTIVE).isEmpty());
        read(0, tag(1, "Mana Flux 30s"));
        game.accept(new Facts.Connection(false));
        assertTrue(values.get(Deployables.ORB).isEmpty());
        assertTrue(values.get(Deployables.ACTIVE).isEmpty());
    }

    @Test
    void flareAndUnknownTimeFallbacks() {
        read(2, head(1, "texture:unknown", null));
        assertTrue(values.get(Deployables.ACTIVE).isEmpty());
        read(2, head(2, "SOS_FLARE", 1000L));
        assertEquals(130L, values.get(Deployables.FLARE_SECONDS).orElseThrow());
        read(2, head(3, "ALERT_FLARE", null));
        advance(8);
        read(2, head(3, "ALERT_FLARE", null), head(4, "RADIANT_POWER_ORB", null));
        assertEquals("Radiant · Alert Flare 2m 52s+", values.get(Deployables.ACTIVE).orElseThrow());
        assertTrue(values.get(Deployables.ORB_SECONDS).isEmpty());
    }

    private void boss(SeenEntity... extra) {
        var stands = new ArrayList<>(List.of(extra));
        stands.add(new SeenEntity(21, "name_tag", "☠ Voidgloom Seraph 15M❤", 10, 67, 0, 1, 2));
        stands.add(new SeenEntity(22, "name_tag", "Spawned by: Me", 10, 66.8, 0, 1, 2));
        read(0, stands.toArray(SeenEntity[]::new));
    }

    @Test
    void onlyRecentMissingPlacementsAfterBossAndCooldown() {
        var missing = listen("missing");
        boss();
        advance(5);
        assertTrue(missing.isEmpty());
        read(0, tag(1, "Mana Flux 30s"));
        boss(tag(1, "Mana Flux 29s"));
        advance(5);
        assertTrue(missing.isEmpty());
        read(0);
        boss();
        advance(4);
        assertTrue(missing.isEmpty());
        advance(1);
        assertEquals(List.of(Map.of("reason", "slayer_boss", "category", "orb")), missing);
        assertTrue(lines.contains("Place your Mana Flux"));
        read(0);
        boss();
        advance(5);
        assertEquals(1, missing.size());
        read(0);
        advance(8 * 86400);
        boss();
        advance(5);
        assertEquals(1, missing.size());
    }

    @Test
    void mineshaftAndOptionalTrophyRiseHaveSeparateCooldowns() {
        var missing = listen("missing");
        read(0, tag(1, "Glacite Lantern 298s"));
        assertEquals(298L, values.get(Deployables.LANTERN_SECONDS).orElseThrow());
        location("mineshaft");
        advance(5);
        assertEquals("mineshaft", missing.getFirst().get("reason"));
        location("crimson_isle");
        try (var total = values.publish(ValueKey.of("fishing.trophy_total", Long.class))) {
            total.set(90L);
            advance(5);
            assertEquals(1, missing.size());
            total.set(91L);
            advance(5);
            assertEquals("trophy_fishing", missing.getLast().get("reason"));
        }
    }
}
