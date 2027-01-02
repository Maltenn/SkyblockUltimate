package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.setting.SettingsPersistence;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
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

class DeployablesTest {
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private List<String> lines;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.showEveryCard();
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
        click("RADIANT_POWER_ORB");
        read(4, tag(1, "Radiant 60s"));
        assertEquals("Radiant", values.get(Deployables.ORB).orElseThrow());
        assertEquals(60L, values.get(Deployables.ORB_SECONDS).orElseThrow());
        advance(49);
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
        click("RADIANT_POWER_ORB");
        read(0, body);
        read(0, body, tag(8, "Radiant 60s"));
        read(0, body, tag(8, "Radiant 59s"));
        assertEquals(1, game.services().trackers().tracker(Deployables.TRACKER).total("orb"));
        advance(49);
        assertEquals(1, warnings.size());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void leavingRangeDebouncesAndReentryClears() {
        var left = listen("left_range");
        click("RADIANT_POWER_ORB");
        read(0, tag(1, "Radiant 60s"));
        read(19, tag(1, "Radiant 59s"));
        assertEquals("Radiant", values.get(Deployables.OUT_OF_RANGE).orElseThrow());
        assertTrue(values.get(Deployables.ORB).isEmpty());
        advance(1);
        assertTrue(left.isEmpty());
        advance(1);
        assertEquals(1, left.size());
        assertEquals(19.0, left.getFirst().get("distance"));
        read(18, tag(1, "Radiant 57s"));
        assertTrue(values.get(Deployables.OUT_OF_RANGE).isEmpty());
        read(22, tag(1, "Radiant 56s"));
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
        settle();
        click("RADIANT_POWER_ORB");
        read(0, tag(1, "Radiant 60s"), body);
        read(20, body);
        advance(1);
        read(50);
        advance(1);
        assertEquals(1, left.size());
        read(3, tag(2, "Radiant 58s"), body);
        assertEquals(1, placed.size());
        assertTrue(expired.isEmpty());
        assertEquals(58L, values.get(Deployables.SOONEST_SECONDS).orElseThrow());
    }

    @Test
    void handoverAndWorldChanges() {
        var expired = listen("expired");
        click("RADIANT_POWER_ORB");
        read(0, tag(1, "Radiant 60s"), tag(2, "Plasmaflux 3s"), head(3, "SOS_FLARE", 1000L));
        assertEquals("Plasmaflux 3s · SOS Flare up to 2m 10s", values.get(Deployables.ACTIVE).orElseThrow());
        assertTrue(values.get(Deployables.SOONEST_SECONDS).isEmpty());
        advance(3);
        assertEquals("Radiant", values.get(Deployables.ORB).orElseThrow());
        assertEquals(57L, values.get(Deployables.SOONEST_SECONDS).orElseThrow());
        advance(1);
        assertEquals(1, expired.size());
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        assertTrue(values.get(Deployables.ACTIVE).isEmpty());
        read(0, tag(1, "Mana Flux 60s"));
        game.accept(new Facts.Connection(false));
        assertTrue(values.get(Deployables.ORB).isEmpty());
        assertTrue(values.get(Deployables.ACTIVE).isEmpty());
    }

    @Test
    void flareAndUnknownTimeFallbacks() {
        read(2, head(1, "texture:unknown", null));
        assertTrue(values.get(Deployables.ACTIVE).isEmpty());
        read(2, head(2, "SOS_FLARE", 1000L));
        // Seen for 50 s by the client, but not by us from its launch: at most 130 s are left.
        assertEquals("SOS Flare up to 2m 10s", values.get(Deployables.ACTIVE).orElseThrow());
        assertTrue(values.get(Deployables.FLARE_SECONDS).isEmpty());
        read(2, head(3, "ALERT_FLARE", null));
        advance(8);
        read(2, head(3, "ALERT_FLARE", null), head(4, "RADIANT_POWER_ORB", null));
        assertEquals("Radiant · Alert Flare up to 2m 52s", values.get(Deployables.ACTIVE).orElseThrow());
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
        click("MANA_FLUX_POWER_ORB");
        read(0, tag(1, "Mana Flux 60s"));
        boss(tag(1, "Mana Flux 59s"));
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
        click("GLACITE_LANTERN");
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

    private static final String WARNING = "22e2bf6c1ec330247927ba63479e5872ac66b06903c86c82b52dac9f1c971458";
    private static final String ALERT = "9d2bf9864720d87fd06b84efa80b795c48ed539b16523c3b1f1990b40c003f6b";
    private static final String SOS = "c0062cc98ebda72a6a4b89783adcef2815b483a01d73ea87b3df76072a89d13b";

    /** A flare's stand as the client reports it: a skin we know, no item, no name. */
    private static SeenEntity flare(int id, String skin, double x, long ageTicks) {
        return new SeenEntity(id, SeenEntity.HEAD, "texture:" + skin, x, 64, 0, 0, 0, ageTicks);
    }

    private void click(String item) {
        game.kernel().events().post(new ItemUsed(new SkyblockItem(item, Optional.empty(), item, List.of(), 1,
                Optional.empty(), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(),
                Optional.empty(), Map.of()), new Vec3(0, 65.62, 0), new Vec3(0, 1, 0), now.toEpochMilli()));
    }

    /** Standing still for a while, so that a stand appearing now really is new. */
    private void settle() {
        read(0);
        advance(4);
        read(0);
    }

    private String hud() {
        game.hud().setExpanded(true);
        var canvas = new TextCanvas(200, 100);
        game.hud().frame(canvas, new HudSpace(1200, 900, 1, 1), Map.of(), null);
        return canvas.toString();
    }

    private String active() {
        return values.get(Deployables.ACTIVE).orElse("");
    }

    @Test
    void ownFlareFromLaunchToEnd() {
        var placed = listen("placed");
        var expiring = listen("expiring");
        var expired = listen("expired");
        settle();
        click("SOS_FLARE");
        advance(1);
        read(0, flare(7, SOS, 6, 0));
        assertEquals("SOS Flare 3m", active());
        var limits = game.services().renderLimits();
        assertTrue(limits.current().local().particles().isEmpty());
        game.kernel().settings().set(Deployables.HIDE_FLAMES, true);
        assertEquals(java.util.Set.of("minecraft:flame"), limits.current().local().particles().iterator().next().types());
        game.kernel().settings().set(Deployables.HIDE_FLAMES, false);
        assertTrue(limits.current().local().particles().isEmpty());
        assertEquals("SOS Flare", values.get(Deployables.FLARE).orElseThrow());
        assertEquals(180L, values.get(Deployables.FLARE_SECONDS).orElseThrow());
        assertEquals(180L, values.get(Deployables.SOONEST_SECONDS).orElseThrow());
        assertEquals(true, placed.getFirst().get("own"));
        assertEquals(1, game.services().trackers().tracker(Deployables.TRACKER).total("flare"));
        advance(169);
        read(0, flare(7, SOS, 6, 169 * 20));
        assertEquals(11L, values.get(Deployables.FLARE_SECONDS).orElseThrow());
        assertTrue(expiring.isEmpty());
        advance(1);
        assertEquals(List.of("title SOS Flare ends in 10s", "sound WARNING"), game.alerts());
        advance(10);
        assertEquals("", active());
        read(0);
        assertEquals(1, placed.size());
        assertEquals(1, expiring.size());
        assertEquals(1, expired.size());
    }

    @Test
    void aFlareMetLateNeverClaimsAnExactTime() {
        var placed = listen("placed");
        var expiring = listen("expiring");
        settings.set(Deployables.WARN_OTHERS, true);
        // Joined beside it.
        read(0, flare(7, SOS, 2, 0));
        assertEquals("SOS Flare up to 3m", active());
        assertTrue(values.get(Deployables.FLARE_SECONDS).isEmpty());
        assertTrue(hud().contains("up to 3m left"), hud());
        // Teleported to it, and walked up to it.
        advance(5);
        read(200);
        advance(5);
        read(200, flare(8, ALERT, 160, 0));
        read(230, flare(9, ALERT, 231, 0));
        assertEquals("Alert Flare up to 3m", active());
        advance(1);
        read(230, flare(9, ALERT, 231, 0));
        assertEquals("Alert Flare up to 2m 59s", active());
        advance(175);
        read(230, flare(9, ALERT, 231, 176 * 20));
        assertEquals("Alert Flare up to 4s", active());
        assertTrue(placed.isEmpty());
        assertTrue(expiring.isEmpty());
        assertEquals(List.of(), game.alerts());
    }

    @Test
    void walkingAwayAndBackKeepsTheKnownEnd() {
        settle();
        read(0, flare(7, ALERT, 10, 0));
        advance(60);
        for (int x = 0; x >= -50; x -= 5) {
            read(x, x >= -35 ? new SeenEntity[] {flare(7, ALERT, 10, 1200)} : new SeenEntity[0]);
        }
        // Somebody else's flare out of range takes no room.
        advance(3);
        assertFalse(hud().contains("Deployables"), hud());
        assertEquals(List.of(), lines);
        read(-20, flare(7, ALERT, 10, 0));
        assertEquals("Alert Flare 1m 57s", active());
    }

    @Test
    void aBetterFlareTakesOverAndOwnRangeWarnsOnce() {
        settle();
        click("WARNING_FLARE");
        read(0, flare(7, WARNING, 1, 0));
        advance(1);
        read(0, flare(7, WARNING, 1, 20), flare(8, SOS, 12, 0));
        assertEquals("SOS Flare 3m", active());
        assertTrue(values.get(Deployables.SOONEST_SECONDS).isEmpty()); // the SOS is not ours
        assertTrue(hud().contains("Warning Flare covered by SOS Flare"), hud());
        read(0, flare(7, WARNING, 1, 40));
        assertEquals("Warning Flare 2m 59s", active());
        for (int x = 0; x >= -45; x -= 5) read(x, flare(7, WARNING, 1, 40));
        assertEquals("Warning Flare", values.get(Deployables.OUT_OF_RANGE).orElseThrow());
        advance(2);
        read(-45, flare(7, WARNING, 1, 80));
        advance(5);
        assertEquals(List.of("Out of Warning Flare range"), lines);
        assertTrue(hud().contains("Out of range"));
    }

    @Test
    void twoPlayersWithTheSameFlare() {
        settle();
        // A neighbour launches right beside us: not ours, and nothing to remind us of later.
        read(0, flare(7, SOS, 1, 0));
        assertTrue(values.get(Deployables.SOONEST_SECONDS).isEmpty());
        assertEquals(0, game.services().trackers().tracker(Deployables.TRACKER).total("flare"));
        advance(60);
        click("SOS_FLARE");
        read(0, flare(7, SOS, 1, 1200), flare(8, SOS, 3, 0));
        assertEquals("SOS Flare 3m", active());
        assertEquals(180L, values.get(Deployables.SOONEST_SECONDS).orElseThrow());
        assertFalse(hud().contains("covered"), hud());
        // One click claims one flare.
        read(0, flare(8, SOS, 3, 0), flare(9, SOS, 3, 0));
        assertEquals(1, game.services().trackers().tracker(Deployables.TRACKER).total("flare"));
    }

    @Test
    void aFlareIsNoNewsAfterAWarp() {
        var placed = listen("placed");
        game.accept(new Facts.Chat(GameText.of("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16"), false));
        settle();
        click("ALERT_FLARE");
        read(0, flare(7, ALERT, 1, 0));
        advance(172);
        assertEquals(1, placed.size());
        assertEquals(2, game.alerts().size());
        game.warp("mini1", "hub", "Apple", "691d6a3b-23ea-4541-80b5-771facc73b16");
        assertEquals("", active());
        read(0, flare(7, ALERT, 1, 0));
        assertEquals("Alert Flare up to 3m", active());
        advance(7);
        assertEquals(1, placed.size());
        assertEquals(2, game.alerts().size());
        assertEquals(1, game.services().trackers().tracker(Deployables.TRACKER).total("flare"));
    }

    private static final String PROFILE = "691d6a3b-23ea-4541-80b5-771facc73b16";

    private void warp() {
        game.warp("mini1", "hub", "Apple", PROFILE);
    }

    private List<Shape.Line> fence() {
        game.ticks(2);
        return game.services().worldShapes().shapes().stream().map(Shape.Line.class::cast).toList();
    }

    /** Every post stands on the ball around a deployable at this height, and at our feet. */
    private void assertFence(double range, double up, int color) {
        var lines = fence();
        assertFalse(lines.isEmpty());
        for (var line : lines) {
            assertEquals(range, Math.hypot(Math.hypot(line.from().x(), line.from().z()), up), .01);
            assertTrue(line.from().y() >= 64 && line.to().y() < 65.5, line.toString());
            assertEquals(color, line.argb());
            assertFalse(line.throughWalls());
        }
    }

    @Test
    void theRangeIsOffUntilAskedFor() {
        settle();
        read(-35, flare(7, SOS, 0, 0));
        assertEquals(List.of(), fence());
        settings.set(Deployables.SHOW_RANGE, true);
        assertFence(40, 0, RangeEdge.INSIDE);
        settings.set(Deployables.SHOW_RANGE, false);
        assertEquals(List.of(), fence());
    }

    @Test
    void theFenceIsOnlyNearTheEdgeAndRedOnceYouLeftYourOwn() {
        settings.set(Deployables.SHOW_RANGE, true);
        settle();
        click("SOS_FLARE");
        read(0, flare(7, SOS, 0, 0));
        assertEquals(63 * 3 + 1, fence().size()); // the whole way round after placing it
        assertFence(40, 0, RangeEdge.INSIDE);
        advance(6);
        read(0, flare(7, SOS, 0, 120));
        assertEquals(List.of(), fence());
        read(-31, flare(7, SOS, 0, 120));
        assertEquals(List.of(), fence());
        read(-35, flare(7, SOS, 0, 120));
        assertFence(40, 0, RangeEdge.INSIDE);
        assertTrue(fence().stream().allMatch(line -> line.from().distanceTo(new Vec3(-35, 64, 0)) < 16));
        read(-43, flare(7, SOS, 0, 120));
        assertFence(40, 0, RangeEdge.OUTSIDE);
        read(-60);
        assertEquals(List.of(), fence());
        read(-35, flare(7, SOS, 0, 120));
        advance(180);
        assertEquals(List.of(), fence()); // burned out
    }

    @Test
    void aFlareOverheadReachesLessFarOnTheGround() {
        settings.set(Deployables.SHOW_RANGE, true);
        settle();
        read(-28, new SeenEntity(7, SeenEntity.HEAD, "texture:" + SOS, 0, 88, 0, 0, 0, 0L));
        assertFence(40, 24, RangeEdge.INSIDE);
    }

    @Test
    void onlyTheOneThatCountsHasAnEdge() {
        settings.set(Deployables.SHOW_RANGE, true);
        settle();
        // A neighbour's flare we walk away from.
        read(-35, flare(7, SOS, 0, 0));
        assertFence(40, 0, RangeEdge.INSIDE);
        read(-41, flare(7, SOS, 0, 0));
        assertEquals(List.of(), fence());
        // Our own weaker one is covered; when the better one is gone, it counts.
        read(-20);
        advance(4);
        click("WARNING_FLARE");
        read(-20, flare(8, WARNING, 0, 0));
        advance(6);
        read(-35, flare(8, WARNING, 0, 120), flare(9, SOS, -35, 0));
        assertEquals(List.of(), fence());
        read(-42, flare(8, WARNING, 0, 120), flare(9, SOS, -35, 0));
        assertEquals(List.of(), fence());
        read(-42, flare(8, WARNING, 0, 120));
        assertFence(40, 0, RangeEdge.OUTSIDE);
    }

    @Test
    void anOrbOfUnknownOwnerHasAnEdgeOnlyWhileItCoversYou() {
        settings.set(Deployables.SHOW_RANGE, true);
        settle();
        read(-15, head(5, "PLASMAFLUX_POWER_ORB", null));
        assertFence(20, 0, RangeEdge.INSIDE);
        read(-22, head(5, "PLASMAFLUX_POWER_ORB", null));
        assertEquals(List.of(), fence());
        assertFalse(hud().contains("Deployables"), hud());
    }

    @Test
    void aWarpTakesTheEdgeAway() {
        settings.set(Deployables.SHOW_RANGE, true);
        settle();
        read(-35, flare(7, SOS, 0, 0));
        assertFence(40, 0, RangeEdge.INSIDE);
        warp();
        assertEquals(List.of(), fence());
        read(-35, flare(7, SOS, 0, 0));
        assertFence(40, 0, RangeEdge.INSIDE);
    }

    @Test
    void theCardSaysTheManaOfWhatCoversYou() {
        settle();
        read(0, flare(7, WARNING, 1, 0));
        assertFalse(hud().contains("mana"), hud());
        read(0, flare(7, WARNING, 1, 0), flare(8, ALERT, 1, 0));
        assertTrue(hud().contains("+50% mana regen"), hud());
        assertFalse(hud().contains("Up to"), hud());
        read(0, flare(9, SOS, 1, 0));
        assertTrue(hud().contains("+125% mana regen"), hud());
        // Only one buff applies: the same number once, and different ones are only a limit.
        read(0, flare(9, SOS, 1, 0), tag(1, "Plasmaflux 40s"));
        assertEquals(2, hud().split("mana regen", -1).length, hud());
        assertFalse(hud().contains("Up to"), hud());
        read(0, flare(9, SOS, 1, 0), tag(1, "Overflux 40s"));
        assertTrue(hud().contains("Up to +125% mana regen"), hud());
        read(-60, flare(9, SOS, 1, 0));
        assertFalse(hud().contains("mana"), hud());
        for (var orb : Map.of("Radiant", "", "Mana Flux", "+50%", "Overflux", "+100%", "Plasmaflux", "+125%").entrySet()) {
            read(0);
            read(0, tag(1, orb.getKey() + " 20s"));
            assertEquals(!orb.getValue().isEmpty(), hud().contains(orb.getValue() + " mana regen"), hud());
        }
    }

    @Test
    void onlyYourOwnOrbIsRedWhenOutOfRange() {
        settle();
        read(0, tag(1, "Plasmaflux 60s"));
        assertTrue(hud().contains("Plasmaflux"), hud());
        read(-25, tag(1, "Plasmaflux 59s"));
        assertFalse(hud().contains("Deployables"), hud());
        read(0);
        click("PLASMAFLUX_POWER_ORB");
        read(0, tag(3, "Plasmaflux 60s"));
        read(-25, tag(3, "Plasmaflux 59s"));
        assertTrue(hud().contains("Out of range"), hud());
    }

    @Test
    void anOrbIsPlacedOnceAndNeverByAWarp() {
        var placed = listen("placed");
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + PROFILE), false));
        read(0, tag(1, "Overflux 40s"));
        assertTrue(placed.isEmpty());
        settle();
        click("PLASMAFLUX_POWER_ORB");
        read(0, tag(2, "Plasmaflux 60s"));
        read(0, tag(2, "Plasmaflux 59s"));
        assertEquals(1, placed.size());
        assertEquals(true, placed.getFirst().get("own"));
        warp();
        read(0, tag(2, "Plasmaflux 55s"));
        advance(1);
        // The next one streams in a moment later.
        read(0, tag(2, "Plasmaflux 54s"), tag(3, "Radiant 20s"));
        assertEquals(1, placed.size());
        // Placed right after arriving: the click tells.
        click("OVERFLUX_POWER_ORB");
        read(0, tag(2, "Plasmaflux 54s"), tag(4, "Overflux 60s"));
        assertEquals(2, placed.size());
        assertEquals("Overflux", placed.getLast().get("kind"));
    }

    @Test
    void settingsSavedBeforeTheRangeExistedStayAsTheyWere(@TempDir Path folder) throws java.io.IOException {
        var file = folder.resolve("old.json");
        java.nio.file.Files.writeString(file, "{\"_version\":1,\"combat.deployables.warn_seconds\":25,"
                + "\"combat.deployables.show_covered\":false}");
        new SettingsPersistence(game.kernel().settings(), file, Runnable::run, message -> { throw new AssertionError(message); }).load();
        assertEquals(25L, settings.get(Deployables.WARN_SECONDS));
        assertEquals(false, settings.get(Deployables.SHOW_COVERED));
        assertEquals(false, settings.get(Deployables.SHOW_RANGE));
        settle();
        read(-35, flare(7, SOS, 0, 0));
        assertEquals(List.of(), fence());
    }

    private long orbs() {
        return (long) game.services().trackers().tracker(Deployables.TRACKER).total("orb");
    }

    private boolean own() {
        return values.get(Deployables.SOONEST_SECONDS).isPresent();
    }

    /** An orb as recorded: the head, and its tag a little higher. */
    private static SeenEntity[] orb(int id, String item, String text, double x) {
        var head = new SeenEntity(id, "head", item, x, 64, 0, 1, 2, 1L);
        return text.isEmpty() ? new SeenEntity[] {head}
                : new SeenEntity[] {head, new SeenEntity(id + 1, "name_tag", text, x, 64.06, 0, 1, 2)};
    }

    private static SeenEntity[] all(SeenEntity[]... stands) {
        return java.util.Arrays.stream(stands).flatMap(java.util.Arrays::stream).toArray(SeenEntity[]::new);
    }

    /** A Black Hole as recorded: the owner line half a block under the timer, the head 2.7 under it. */
    private static SeenEntity[] hole(int id, String time, String owner, double x) {
        return new SeenEntity[] {new SeenEntity(id, "head", "MEDIUM_POCKET_BLACK_HOLE", x, 64, 0, 1, 2, 2L),
                new SeenEntity(id + 1, "name_tag", "Spawned by: " + owner, x, 66.19, 0, 1, 2),
                new SeenEntity(id + 2, "name_tag", "Black Hole" + time, x, 66.69, 0, 1, 2)};
    }

    private void refused() {
        game.accept(new Facts.Chat(GameText.of("This ability is on cooldown for 3s."), false));
    }

    @Test
    void aStrangersFreshOrbBesideYouIsNotYours() {
        var placed = listen("placed");
        settle();
        // Recorded on 2026-12-17: somebody else's, one tick old.
        read(0, orb(10, "OVERFLUX_POWER_ORB", "Overflux 60s", 2.9));
        assertFalse(own());
        assertEquals(false, placed.getFirst().get("own"));
        assertEquals(0, orbs());
        for (int x = 0; x >= -20; x -= 5) read(x, orb(10, "OVERFLUX_POWER_ORB", "Overflux 58s", 2.9));
        advance(3);
        assertEquals(List.of(), lines);
        // Another kind in your hand says nothing about it either.
        click("RADIANT_POWER_ORB");
        read(0, orb(12, "OVERFLUX_POWER_ORB", "Overflux 60s", 2.9));
        assertFalse(own());
    }

    @Test
    void aHalfSpentRadiantIsNotTheOneYouJustPlaced() {
        // Right after a warp, old stands stream in after your click.
        click("RADIANT_POWER_ORB");
        read(0, orb(10, "RADIANT_POWER_ORB", "", 3));
        read(0, orb(10, "RADIANT_POWER_ORB", "Radiant 32s", 3));
        assertFalse(own());
        assertEquals(0, orbs());
        // The click still counts for the one it placed, and that one leads the row.
        advance(1);
        read(0, all(orb(10, "RADIANT_POWER_ORB", "Radiant 31s", 3), orb(20, "RADIANT_POWER_ORB", "Radiant 60s", 1)));
        assertEquals("Radiant 1m", active());
        assertEquals(60L, values.get(Deployables.SOONEST_SECONDS).orElseThrow());
        assertFalse(hud().contains("covered"), hud());
        assertEquals(1, orbs());
    }

    @Test
    void ofTwoNewOrbsTheOneAtYourClickIsYours() {
        settle();
        click("OVERFLUX_POWER_ORB");
        read(0, all(orb(10, "OVERFLUX_POWER_ORB", "Overflux 60s", 5), orb(20, "OVERFLUX_POWER_ORB", "Overflux 59s", 1)));
        assertEquals(59L, values.get(Deployables.SOONEST_SECONDS).orElseThrow());
        assertEquals(1, orbs());
        // Far from the click, or long after it, is somebody else's.
        read(0);
        click("PLASMAFLUX_POWER_ORB");
        read(0, orb(30, "PLASMAFLUX_POWER_ORB", "Plasmaflux 60s", 15));
        assertFalse(own());
        read(0);
        advance(4);
        read(0, orb(40, "PLASMAFLUX_POWER_ORB", "Plasmaflux 60s", 1));
        assertFalse(own());
    }

    @Test
    void aRefusedClickClaimsNothing() {
        settle();
        click("OVERFLUX_POWER_ORB");
        refused();
        read(0, orb(10, "OVERFLUX_POWER_ORB", "Overflux 60s", 2.9));
        assertFalse(own());
        read(0);
        // A double click places one and is refused one.
        click("OVERFLUX_POWER_ORB");
        click("OVERFLUX_POWER_ORB");
        refused();
        read(0, orb(20, "OVERFLUX_POWER_ORB", "Overflux 60s", 1));
        assertTrue(own());
        // The answer to another item leaves the orb alone.
        read(0);
        click("MANA_FLUX_POWER_ORB");
        click("ASPECT_OF_THE_END");
        refused();
        read(0, orb(30, "MANA_FLUX_POWER_ORB", "Mana Flux 60s", 1));
        assertTrue(own());
    }

    @Test
    void replacingYourOwnOrbStartsOver() {
        var placed = listen("placed");
        var expired = listen("expired");
        settle();
        click("OVERFLUX_POWER_ORB");
        read(0, orb(10, "OVERFLUX_POWER_ORB", "Overflux 60s", 1));
        advance(52);
        assertEquals(1, game.alerts().stream().filter(a -> a.startsWith("title")).count());
        click("OVERFLUX_POWER_ORB");
        read(0, orb(20, "OVERFLUX_POWER_ORB", "", 1));
        read(0, orb(20, "OVERFLUX_POWER_ORB", "Overflux 60s", 1));
        assertEquals(60L, values.get(Deployables.SOONEST_SECONDS).orElseThrow());
        assertEquals(2, placed.size());
        assertEquals(1, expired.size());
        assertEquals(2, orbs());
        advance(51);
        assertEquals(2, game.alerts().stream().filter(a -> a.startsWith("title")).count());
    }

    @Test
    void comingBackToYourOrbItIsStillYoursAsAnotherEntity() {
        var placed = listen("placed");
        var expired = listen("expired");
        settle();
        click("PLASMAFLUX_POWER_ORB");
        read(0, orb(10, "PLASMAFLUX_POWER_ORB", "Plasmaflux 60s", 1));
        for (int x = 0; x >= -50; x -= 5) read(x, x >= -45 ? orb(10, "PLASMAFLUX_POWER_ORB", "Plasmaflux 60s", 1) : new SeenEntity[0]);
        advance(10);
        for (int x = -45; x <= -25; x += 5) read(x);
        read(-24, orb(30, "PLASMAFLUX_POWER_ORB", "", 1));
        read(-20, orb(30, "PLASMAFLUX_POWER_ORB", "Plasmaflux 50s", 1));
        read(0, orb(30, "PLASMAFLUX_POWER_ORB", "Plasmaflux 50s", 1));
        assertEquals(50L, values.get(Deployables.SOONEST_SECONDS).orElseThrow());
        assertEquals(List.of("Out of Plasmaflux range"), lines);
        assertEquals(1, placed.size());
        assertEquals(1, orbs());
        assertTrue(expired.isEmpty());
        // A tag seen before its head is the same orb too.
        settle();
        read(0, tag(41, "Mana Flux 60s"));
        read(0, all(new SeenEntity[] {tag(41, "Mana Flux 60s")}, orb(40, "MANA_FLUX_POWER_ORB", "", 0)));
        assertEquals(1, placed.stream().filter(event -> event.get("kind").equals("Mana Flux")).count());
    }

    @Test
    void anOrbThatLastsLongerHasItsOwnFullMeter() {
        settle();
        click("OVERFLUX_POWER_ORB");
        read(0, orb(10, "OVERFLUX_POWER_ORB", "Overflux 120s", 1));
        assertEquals(120L, values.get(Deployables.SOONEST_SECONDS).orElseThrow());
        for (String time : List.of("298s", "300s", "600s")) {
            read(0);
            click("UMBERELLA");
            read(0, tag(20, "Umberella " + time));
            assertTrue(own(), time);
        }
        read(0);
        click("UMBERELLA");
        read(0, tag(21, "Umberella 250s"));
        assertFalse(own());
    }

    @Test
    void aBlackHoleBelongsToTheNameUnderItsTimer() {
        var placed = listen("placed");
        settle();
        // You clicked, but this one is somebody else's.
        click("SMALL_POCKET_BLACK_HOLE");
        read(0, hole(10, "", "Alex", 2));
        assertEquals("Black Hole", active());
        assertTrue(placed.isEmpty());
        read(0, hole(10, " 179s", "Alex", 2));
        assertFalse(own());
        assertEquals(false, placed.getFirst().get("own"));
        // Yours, thrown further than you can reach.
        read(0, hole(20, "", "Me", 12));
        read(0, hole(20, " 179s", "Me", 12));
        assertEquals(179L, values.get(Deployables.SOONEST_SECONDS).orElseThrow());
        assertEquals(true, placed.getLast().get("own"));
        assertEquals(179L, placed.getLast().get("seconds"));
        assertEquals(2, placed.size());
    }

    @Test
    void yourBlackHoleIsNoNewsAfterAWarp() {
        var placed = listen("placed");
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + PROFILE), false));
        settle();
        click("LARGE_POCKET_BLACK_HOLE");
        read(0, hole(10, " 179s", "Me", 2));
        advance(171);
        assertEquals(2, game.alerts().size());
        warp();
        read(-30, hole(10, " 8s", "Me", 2));
        assertFalse(hud().contains("Out of range"), hud());
        read(-10, hole(10, " 8s", "Me", 2));
        advance(1);
        assertTrue(own());
        assertEquals(1, placed.size());
        assertEquals(2, game.alerts().size());
        assertEquals(1, game.services().trackers().tracker(Deployables.TRACKER).total("black_hole"));
    }

    @Test
    void anOrbIsNotClaimedAgainAfterAWarp() {
        var placed = listen("placed");
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + PROFILE), false));
        settle();
        click("RADIANT_POWER_ORB");
        warp();
        read(0, orb(10, "RADIANT_POWER_ORB", "Radiant 60s", 1));
        assertFalse(own());
        assertTrue(placed.isEmpty());
    }

    /** Turning the built-in alert off is what a player with an own rule for it does. */
    @Test
    void missingStillFiresForOwnRulesWithTheLineOff() {
        settings.set(Deployables.REMIND, false);
        var missing = listen("missing");
        click("GLACITE_LANTERN");
        read(0, tag(1, "Glacite Lantern 298s"));
        location("mineshaft");
        advance(5);
        assertEquals(1, missing.size());
        assertEquals(List.of(), lines);
    }
}
