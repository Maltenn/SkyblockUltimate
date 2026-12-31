package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GreenhouseTest {
    @TempDir Path folder;
    private Instant now = Instant.parse("2026-12-17T10:00:00Z");
    private ReplayHarness game;
    private Values values;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("garden");
        profile(1);
    }

    @AfterEach
    void checkErrors() {
        assertEquals(List.of(), game.errors());
    }

    private void island(String name) {
        game.accept(new Facts.Location("mini70CE", "SKYBLOCK", null, name, null));
    }

    private void profile(int id) {
        game.accept(new Facts.Chat(GameText.of("Profile ID: 12345678-1234-1234-1234-123456789ab" + id), false));
    }

    private List<Map<String, Object>> listen(String name) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("garden.greenhouse_" + name), events::add);
        return events;
    }

    @Test
    void jellybeansCanBeHiddenOnTheGarden() {
        assertEquals(Set.of(), heads());
        game.kernel().settings().set(Greenhouse.HIDE_JELLYBEANS, true);
        assertEquals(Set.of(Greenhouse.JELLYBEAN), heads());
        island("hub");
        assertEquals(Set.of(), heads());
        island("garden");
        assertEquals(Set.of(Greenhouse.JELLYBEAN), heads());
        game.kernel().settings().set(Greenhouse.HIDE_JELLYBEANS, false);
        assertEquals(Set.of(), heads());
    }

    private Set<String> heads() {
        return game.services().renderLimits().current().props().wornHeads();
    }

    private void open() {
        game.accept(new Facts.MenuOpened(1, GameText.of("Crop Diagnostics"), 54));
        contents("1h 40m 20s", "Status: Harvestable", "This crop doesn't need water!");
    }

    private static SlotItem item(int slot, String id, String line) {
        return new SlotItem(slot, "minecraft:" + id, null, 1, GameText.of(id), List.of(GameText.of(line)));
    }

    private void contents(String time, String status, String water) {
        game.accept(new Facts.MenuContents(1, List.of(item(0, "glass_pane", ""),
                item(1, "beacon", ""), item(2, "water_bucket", ""),
                item(20, "clock", "Next Stage: " + time), item(21, "water_bucket", water),
                item(24, "beacon", status))));
    }

    private Optional<SlotDecoration> mark(int slot) {
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu);
    }

    private void advance(long seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    @Test
    void timerAndGardenAlertOnce() {
        var readings = listen("stage_read");
        var ready = listen("stage_ready");
        open();
        assertEquals(6020L, values.get(Greenhouse.NEXT_STAGE).orElseThrow());
        assertEquals(List.of(Map.of("seconds", 6020L)), readings);
        advance(6020);
        assertTrue(values.get(Greenhouse.READY).orElseThrow());
        assertEquals(0L, values.get(Greenhouse.NEXT_STAGE).orElseThrow());
        advance(10);
        assertEquals(List.of(Map.of("overdue_seconds", 0L)), ready);
        assertEquals(List.of("title Greenhouse ready", "sound PING"), game.alerts());
    }

    @Test
    void alertsElsewhereWithoutChat() {
        open();
        island("hub");
        advance(6020);
        assertEquals(List.of("title Greenhouse ready", "sound PING"), game.alerts());
    }

    private void restart() {
        game.services().trackers().flush();
        checkErrors();
        start();
    }

    @Test
    void offlineStageAlertsOnceAcrossRestarts() {
        open();
        now = now.plusSeconds(6030);
        restart();
        var events = listen("stage_ready");
        game.ticks(60);
        assertEquals(List.of(Map.of("overdue_seconds", 10L)), events);
        assertEquals(List.of("title Greenhouse ready", "sound PING"), game.alerts());
        restart();
        game.ticks(40);
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void switchesProfiles() {
        open();
        profile(2);
        assertTrue(values.get(Greenhouse.NEXT_STAGE).isEmpty());
        assertTrue(values.get(Greenhouse.STATUS).isEmpty());
        advance(10);
        profile(1);
        assertEquals(6010L, values.get(Greenhouse.NEXT_STAGE).orElseThrow());
    }

    @Test
    void marksOnlyChosenSlotsAndHonorsSettings() {
        var green = Optional.of(SlotDecoration.highlight(0x8056DF94));
        var amber = Optional.of(SlotDecoration.highlight(0x80FFAC42));
        open();
        assertEquals(green, mark(24));
        assertEquals(green, mark(21));
        for (int i = 0; i <= 2; i++) assertTrue(mark(i).isEmpty());
        contents("20s", "Drops: Wheat", "");
        assertEquals(amber, mark(24));
        assertEquals(amber, mark(21));
        assertEquals("low", values.get(Greenhouse.WATER).orElseThrow());
        contents("20s", "", "");
        assertEquals(Optional.of(SlotDecoration.highlight(0x60F7768E)), mark(24));
        game.kernel().settings().set(Greenhouse.HIGHLIGHT_HARVEST, false);
        assertTrue(mark(24).isEmpty());
        assertEquals(amber, mark(21));
        game.kernel().settings().set(Greenhouse.HIGHLIGHT_WATER, false);
        assertTrue(mark(21).isEmpty());
        game.kernel().settings().set(Greenhouse.HIGHLIGHT_HARVEST, true);
        game.kernel().settings().set(Greenhouse.HIGHLIGHT_WATER, true);
        assertEquals(amber, mark(21));
        game.accept(new Facts.MenuOpened(1, GameText.of("Crop Analyzer"), 54));
        contents("20s", "", "");
        assertTrue(mark(24).isEmpty());
        assertTrue(mark(21).isEmpty());
    }

    @Test
    void diagnosedOncePerOpenAndDebouncesReadings() {
        var diagnosis = listen("diagnosed");
        var readings = listen("stage_read");
        open();
        assertEquals("harvestable", values.get(Greenhouse.STATUS).orElseThrow());
        assertTrue(values.get(Greenhouse.HARVESTABLE).orElseThrow());
        assertEquals("ok", values.get(Greenhouse.WATER).orElseThrow());
        contents("1h 40m 15s", "Rewards: Wheat", "");
        assertEquals(List.of(Map.of("status", "harvestable", "harvestable", true, "water", "ok")), diagnosis);
        assertEquals(1, readings.size());
        contents("20s", "", "");
        assertEquals(2, readings.size());
        game.accept(new Facts.MenuClosed(1));
        open();
        assertEquals(2, diagnosis.size());
    }

    @Test
    void diagnosedOnceWhenTheStatusComesATickLater() {
        var diagnosis = listen("diagnosed");
        game.menuInTwoParts(1, "Crop Diagnostics", List.of(item(20, "clock", "Next Stage: 20s"),
                item(21, "water_bucket", "This crop doesn't need water!"), item(24, "beacon", "Status: Harvestable"),
                item(49, "barrier", "")));
        contents("20s", "Status: Harvestable", "This crop doesn't need water!");
        assertEquals(List.of(Map.of("status", "harvestable", "harvestable", true, "water", "ok")), diagnosis);
    }

    @Test
    void staleClearsValuesAndHud() {
        game.kernel().settings().set(Greenhouse.READY_HOURS, 1L);
        open();
        advance(6020 + 7200);
        assertTrue(values.get(Greenhouse.READY).isEmpty());
        assertTrue(values.get(Greenhouse.NEXT_STAGE).isEmpty());
        assertTrue(values.get(Greenhouse.WATER).isEmpty());
        assertTrue(values.get(Greenhouse.HARVESTABLE).isEmpty());
        assertTrue(values.get(Greenhouse.STATUS).isEmpty());
        assertFalse(plain(GardenHud.content(values)).contains("Greenhouse"));
    }

    @Test
    void mutedStillTriggersAndConsumesAlert() {
        var events = listen("stage_ready");
        game.kernel().settings().set(Greenhouse.READY_ALERT, false);
        open();
        advance(6020);
        game.kernel().settings().set(Greenhouse.READY_ALERT, true);
        advance(1);
        assertEquals(1, events.size());
        assertTrue(game.alerts().isEmpty());
    }

    private static String plain(Element element) {
        return switch (element) {
            case Element.Text text -> text.spans().stream().map(Span::text).collect(Collectors.joining());
            case Element.Box box -> plain(box.child());
            case Element.Flow flow -> flow.children().stream().map(GreenhouseTest::plain)
                    .filter(s -> !s.isEmpty()).collect(Collectors.joining(" "));
            default -> "";
        };
    }

    @Test
    void panelCountdownAndReady() {
        assertFalse(plain(GardenHud.content(values)).contains("Greenhouse"));
        open();
        assertTrue(plain(GardenHud.content(values)).contains("Greenhouse growth in 1h 40m"));
        advance(6020 + 7200);
        assertTrue(plain(GardenHud.content(values)).contains("Greenhouse Ready"));
    }

    @Test
    void anotherPlayersCropDiagnosticsStartNoTimer() {
        var readings = listen("stage_read");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK GUEST"), List.of()));
        open();
        assertEquals(List.of(), readings);
    }
}
