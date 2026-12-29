package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.FullInventory.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FullInventoryTest {
    private ReplayHarness game;
    private Settings settings;
    private Instant now = Instant.EPOCH;
    private final List<Map<String, Object>> low = new ArrayList<>();
    private final List<Map<String, Object>> full = new ArrayList<>();
    private final List<Map<String, Object>> cleared = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listen(Id.of("inventory.low"), low::add);
        game.services().triggers().listen(Id.of("inventory.full"), full::add);
        game.services().triggers().listen(Id.of("inventory.cleared"), cleared::add);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void occupied(int count, int... extra) {
        var item = GriffinJudgeTest.item("COBBLESTONE", "");
        Map<Integer, SkyblockItem> slots = new HashMap<>();
        for (int i = 0; i < count; i++) slots.put(i, item);
        for (int slot : extra) slots.put(slot, item);
        game.kernel().events().post(new InventorySnapshot(slots));
    }

    private void advance(int ticks) {
        now = now.plusMillis(50L * ticks);
        game.ticks(ticks);
    }

    private Object value(String key) {
        return game.session().values().get(Id.of("inventory." + key)).orElse(null);
    }

    private Element chip() {
        return content(game.session().values());
    }

    private List<String> alerts() {
        return game.alerts().stream()
                .filter(line -> line.startsWith("title ") || line.equals("sound PING")).toList();
    }

    private void unknown() {
        for (String key : List.of("empty_slots", "used_slots", "low", "full")) assertNull(value(key));
        assertEquals(Element.EMPTY, chip());
    }

    @Test
    void countsOnlyStorageAndEscalatesThenClearsOnce() {
        unknown();
        occupied(33, -1, 36, 37, 38, 39, 40);
        assertEquals(3L, value("empty_slots"));
        assertEquals(33L, value("used_slots"));
        assertEquals(true, value("low"));
        assertEquals(false, value("full"));
        assertEquals(Element.EMPTY, chip(), "three free slots are no card");
        advance(9);
        assertTrue(alerts().isEmpty());
        occupied(33);
        advance(1);
        assertEquals(List.of("title 3 slots free", "sound PING"), alerts());
        assertEquals(List.of(Map.of("empty", 3L, "threshold", 3L)), low);
        occupied(36);
        assertEquals(true, value("full"));
        assertNotEquals(Element.EMPTY, chip());
        advance(10);
        assertEquals(List.of("title 3 slots free", "sound PING", "title Inventory full", "sound PING"), alerts());
        assertEquals(List.of(Map.of("empty", 0L)), full);
        occupied(32);
        assertTrue(cleared.isEmpty());
        occupied(31);
        occupied(30);
        assertEquals(List.of(Map.of("empty", 5L)), cleared);
        assertEquals(Element.EMPTY, chip());
    }

    @Test
    void rulesStillWorkWithBothNoticesOff() {
        settings.set(TITLE, false);
        settings.set(SOUND, false);
        settings.set(SETTLE_TICKS, 0L);
        occupied(35);
        occupied(36);
        assertEquals(1, low.size());
        assertEquals(1, full.size());
        assertTrue(alerts().isEmpty());
    }

    @Test
    void skipSurvivesWarpDuringSettleWithoutSuppressingNextCrossing() {
        settings.set(SKIP_ISLANDS, "garden, HuB ");
        occupied(36);
        advance(10);
        assertEquals(0L, value("empty_slots"));
        assertEquals(Element.EMPTY, chip());
        occupied(31);
        occupied(33);
        advance(3);
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "mining_3", null));
        assertEquals(Element.EMPTY, chip());
        advance(7);
        occupied(33);
        advance(10);
        assertTrue(alerts().isEmpty());
        assertTrue(low.isEmpty() && full.isEmpty() && cleared.isEmpty());
        occupied(31);
        assertTrue(cleared.isEmpty());
        occupied(35);
        advance(10);
        assertEquals(List.of("title 1 slot free", "sound PING"), alerts());
        occupied(36);
        assertNotEquals(Element.EMPTY, chip(), "not skipped here");
    }

    @Test
    void warpKeepsWarningButNameAndIdSwitchesResetIt() {
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Apple"), false));
        occupied(36);
        advance(10);
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "garden", null));
        occupied(36);
        advance(10);
        assertEquals(1, full.size());
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Banana"), false));
        unknown();
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000001"), false));
        occupied(36);
        advance(10);
        assertEquals(2, full.size());
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000002"), false));
        unknown();
        occupied(36);
        advance(10);
        assertEquals(3, full.size());
    }

    @Test
    void liveSettingsAndTransientStacks() {
        occupied(33);
        advance(5);
        occupied(31);
        advance(10);
        assertTrue(low.isEmpty());
        settings.set(THRESHOLD, 5L);
        assertEquals(true, value("low"));
        assertEquals(Element.EMPTY, chip(), "five free slots are no card");
        advance(4);
        settings.set(SETTLE_TICKS, 6L);
        advance(1);
        assertTrue(low.isEmpty());
        advance(1);
        assertEquals(List.of(Map.of("empty", 5L, "threshold", 5L)), low);
        occupied(36);
        assertNotEquals(Element.EMPTY, chip());
        settings.set(HUD, false);
        assertEquals(Element.EMPTY, chip());
        settings.set(HUD, true);
        assertNotEquals(Element.EMPTY, chip());
    }

    @Test
    void disableWithdrawsValuesAndCancelsPendingTask() {
        occupied(36);
        settings.set(Setting.toggle("everyday.full_inventory.enabled", true), false);
        game.kernel().features().refresh();
        unknown();
        advance(20);
        assertTrue(full.isEmpty());
        assertTrue(alerts().isEmpty());
    }

    private void connect(int profile) {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "garden", null));
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: P" + profile), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-00000000000" + profile), false));
    }

    @Test
    void newConnectionKeepsTheWarningUntilTheProfileChanges() {
        connect(1);
        occupied(36);
        advance(10);
        assertEquals(1, full.size());
        now = now.plusSeconds(60);
        connect(1);
        unknown();
        occupied(36);
        advance(10);
        assertEquals(1, full.size());
        assertEquals(true, value("full"));
        connect(2);
        occupied(36);
        advance(10);
        assertEquals(2, full.size());
    }
}
