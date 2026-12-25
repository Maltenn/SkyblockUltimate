package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GardenToolsTest {
    private static final String PROFILE = "12345678-1234-1234-1234-123456789ab1";
    private static final String LOOT = PestLootPatterns.LOOT.examples().getFirst();
    private static final String SHOT = "minecraft:entity.wither.shoot";
    private static final String PORTAL = "minecraft:block.portal.travel";
    private static final Vec3 POS = new Vec3(0, 70, 0);
    private static final SkyblockItem BOOTS = new SkyblockItem("BOOTS", Optional.empty(), "", List.of(), 1,
            Optional.empty(), "BOOTS", false, Optional.of("mantid"), 0, 0, false, Map.of(), Map.of(), List.of(),
            Optional.empty(), Map.of());
    private final List<Map<String, Object>> endings = new ArrayList<>();
    private final List<SoundHeard> stopped = new ArrayList<>();
    private long now;
    private boolean ready = true;
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private ValuePublisher<SkyblockItem> boots, held;

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var ids = Set.of(Id.of("garden.mantid"), Id.of("garden.quiet"));
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), new ModuleDescriptor(
                module.id(), module.dependsOn(), module.features().stream().filter(f -> ids.contains(f.id())).toList()));
        game.services().setSounds(new Sounds() {
            @Override public boolean available() { return true; }
            @Override public boolean quietAvailable() { return ready; }
            @Override public Subscription watch(Set<String> ids) {
                assertEquals(Set.of(SHOT, PORTAL), ids);
                return () -> {};
            }
            @Override public void quietCurrent(SoundHeard play) { stopped.add(play); }
            @Override public Subscription quiet(Map<String, Integer> gaps) { throw new AssertionError(); }
        });
        settings = game.kernel().settings();
        values = game.session().values();
        for (var id : ids) settings.set(Setting.toggle(id + ".enabled", false), true);
        game.kernel().features().refresh();
        game.warp("mini1", "garden", "Apple", PROFILE);
        game.services().triggers().listen(Id.of("garden.mantid_ending"), endings::add);
        boots = values.publish(SkyblockValues.ARMOR_BOOTS);
        held = values.publish(SkyblockValues.HELD_ITEM);
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }
    private void at(long ms) { now = ms; game.ticks(20); }
    private void farm() { game.kernel().events().post(new BlockBroken("minecraft:wheat", POS, now)); }
    private void kills(int n) {
        boots.set(BOOTS);
        for (int i = 0; i < n; i++) chat(LOOT);
    }

    @Test void countOnlyAtKillAndIgnoreQuotes() {
        chat(LOOT);
        boots.set(BOOTS);
        chat(LOOT.replace("Potato", "Carrot"));
        chat("Player: " + LOOT);
        assertEquals(0L, values.get(Mantid.STACKS).orElseThrow());
        assertFalse(GardenHud.content(values).toString().contains("Mantid"));
        chat(LOOT);
        chat(LOOT.replace("Potato", "Carrot"));
        boots.clear();
        chat(LOOT);
        assertEquals(1L, values.get(Mantid.STACKS).orElseThrow());
        assertTrue(GardenHud.content(values).toString().contains("1/20 · 1 ends in 10:00"));
    }

    @Test void inclusiveGroupingAndIndependentExpiry() {
        kills(1);
        at(10_000);
        kills(1);
        at(10_001);
        kills(1);
        assertEquals(2L, values.get(Mantid.COUNT).orElseThrow());
        at(599_999);
        assertEquals(1L, values.get(Mantid.NEXT).orElseThrow());
        at(600_000);
        assertEquals(2L, values.get(Mantid.STACKS).orElseThrow());
        at(610_001);
        assertEquals(0L, values.get(Mantid.STACKS).orElseThrow());
        assertTrue(values.get(Mantid.NEXT).isEmpty());
        assertTrue(values.get(Mantid.COUNT).isEmpty());
    }

    @Test void capDropsOldest() {
        kills(1);
        at(15_000);
        kills(20);
        assertEquals(20L, values.get(Mantid.STACKS).orElseThrow());
        at(600_000);
        assertEquals(20L, values.get(Mantid.STACKS).orElseThrow());
        assertTrue(endings.isEmpty());
    }

    @Test void farmingNoticeCountsAcrossDisplayGroupsOnce() {
        kills(3);
        at(15_000);
        kills(2);
        at(100_000);
        kills(5);
        at(570_000);
        farm();
        at(584_999);
        assertTrue(endings.isEmpty());
        at(585_000);
        at(586_000);
        assertEquals(List.of(Map.of("count", 5L, "stacks", 10L)), endings);
        assertTrue(game.said().toString().contains("Mantid · 5 stacks end in 30s"));
        assertTrue(game.alerts().isEmpty());
        at(670_000);
        farm();
        at(671_000);
        assertEquals(1, endings.size());
    }

    @Test void lateReturnUsesTimeLeftAndOptionalSound() {
        settings.set(Mantid.LIMIT, 1L);
        settings.set(Mantid.SOUND, true);
        kills(1);
        at(580_000);
        farm();
        at(581_000);
        assertTrue(game.said().toString().contains("Mantid · 1 stack ends in 19s"));
        assertEquals(List.of("sound PING"), game.alerts());
    }

    @Test void customGroupingDoesNotChangeTheTriggerOrForceALine() {
        settings.set(Mantid.ALERT, false);
        settings.set(Mantid.GROUP, 1L);
        kills(2);
        at(2000);
        kills(3);
        assertEquals(2L, values.get(Mantid.COUNT).orElseThrow());
        at(570_000);
        farm();
        at(572_000);
        assertEquals(List.of(Map.of("count", 5L, "stacks", 5L)), endings);
        assertTrue(game.said().isEmpty());
    }

    @Test void theNextGroupWarnsAgainAfterFiveMinutes() {
        kills(5);
        at(400_000);
        kills(5);
        at(570_000);
        farm();
        at(571_000);
        at(969_000);
        farm();
        assertEquals(1, endings.size());
        at(970_000);
        assertEquals(List.of(Map.of("count", 5L, "stacks", 10L), Map.of("count", 5L, "stacks", 5L)), endings);
    }

    @Test void anyMantidPieceCountsAndAnotherReforgeDoesNot() {
        var helmet = values.publish(SkyblockValues.ARMOR_HELMET);
        helmet.set(ToolCheckTest.tool("HELMET", 1));
        chat(LOOT);
        assertEquals(0L, values.get(Mantid.STACKS).orElseThrow());
        helmet.set(BOOTS);
        chat(LOOT);
        assertEquals(1L, values.get(Mantid.STACKS).orElseThrow());
    }

    @Test void switchingItOffTakesTheRowAwayAndBackOnStartsEmpty() {
        kills(3);
        var on = Setting.toggle("garden.mantid.enabled", false);
        settings.set(on, false);
        game.kernel().features().refresh();
        assertTrue(values.get(Mantid.STACKS).isEmpty());
        assertTrue(values.get(Mantid.NEXT).isEmpty());
        assertFalse(GardenHud.content(values).toString().contains("Mantid"));
        kills(2);
        settings.set(on, true);
        game.kernel().features().refresh();
        assertEquals(0L, values.get(Mantid.STACKS).orElseThrow());
        kills(1);
        assertEquals(1L, values.get(Mantid.STACKS).orElseThrow());
    }

    @Test void idleOrUnequippedIsSilent() {
        kills(5);
        farm();
        at(570_000);
        boots.clear();
        farm();
        at(571_000);
        assertTrue(endings.isEmpty());
        assertTrue(game.said().isEmpty());
    }

    @Test void warpAndProfileForgetTheQueue() {
        kills(5);
        at(569_000);
        farm();
        game.warp("mini2", "garden", "Apple", PROFILE);
        at(570_000);
        assertEquals(0L, values.get(Mantid.STACKS).orElseThrow());
        assertTrue(game.said().isEmpty());
        kills(1);
        held.set(VacuumReadTest.bag("a", 1));
        held.clear();
        chat("Profile ID: 12345678-1234-1234-1234-123456789ab2");
        assertEquals(0L, values.get(Mantid.STACKS).orElseThrow());
        play(SHOT, 1);
        assertTrue(stopped.isEmpty());
    }

    private void play(String id, float pitch) {
        game.kernel().events().post(new SoundHeard(id, pitch, 1, POS, false, now));
    }

    @Test void onlyRecentVacuumInGarden() {
        play(SHOT, 1);
        assertTrue(stopped.isEmpty());
        held.set(VacuumReadTest.bag("a", 1));
        play(SHOT, 1);
        held.clear();
        at(500);
        play(SHOT, 1);
        assertEquals(2L, values.get(GardenQuiet.MUTED).orElseThrow());
        at(1500);
        play(SHOT, 1);
        game.warp("mini2", "dynamic", "Apple", PROFILE);
        held.set(VacuumReadTest.bag("a", 1));
        play(SHOT, 1);
        play(PORTAL, 94f / 63);
        assertEquals(2, stopped.size());
        assertTrue(values.get(GardenQuiet.ACTIVE).isEmpty());
    }

    @Test void thinAllowsFirstThenOneEveryThreeSeconds() {
        held.set(VacuumReadTest.item("HOOVERIUS", "", null));
        settings.set(GardenQuiet.VACUUM, "thin");
        play(SHOT, 1);
        at(2999);
        play(SHOT, 1);
        at(3000);
        play(SHOT, 1);
        assertEquals(1, stopped.size());
        assertEquals(2999, stopped.getFirst().atMillis());
        settings.set(GardenQuiet.VACUUM, "keep");
        settings.set(GardenQuiet.HOE, "keep");
        play(SHOT, 1);
        play(PORTAL, 94f / 63);
        assertFalse(values.get(GardenQuiet.ACTIVE).orElseThrow());
        assertEquals(1, stopped.size());
    }

    @Test void onlyHoePitchAndHealthyHook() {
        play(PORTAL, 1);
        play(PORTAL, 1.4920635f);
        play(PORTAL, 94f / 63 + 0.00049f);
        play(PORTAL, 94f / 63 - 0.00051f);
        game.kernel().events().post(new SoundHeard(PORTAL, 94f / 63, 1, POS, true, now));
        assertEquals(2, stopped.size());
        ready = false;
        at(1000);
        assertFalse(values.get(GardenQuiet.AVAILABLE).orElseThrow());
        play(PORTAL, 94f / 63);
        assertEquals(2, stopped.size());
    }

    @Test void aKillBeforeTheFirstProfileIdCounts() {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.Location("mini3", "SKYBLOCK", null, "garden", null));
        assertTrue(values.get(SkyblockValues.PROFILE_ID).isEmpty());
        kills(2);
        chat("Profile ID: " + PROFILE);
        assertEquals(2L, values.get(Mantid.STACKS).orElseThrow());
        chat("Profile ID: 12345678-1234-1234-1234-123456789ab2");
        assertEquals(0L, values.get(Mantid.STACKS).orElseThrow());
    }
}
