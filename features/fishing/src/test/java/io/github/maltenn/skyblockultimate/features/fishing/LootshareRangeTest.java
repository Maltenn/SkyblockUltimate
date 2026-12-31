package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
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

class LootshareRangeTest {
    private static final String SHARE = "LOOT SHARE You received loot for assisting Finch!";
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private Tracker tracker;
    private final List<Map<String, Object>> results = new ArrayList<>();
    private final List<String> lines = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("crimson_isle");
        values = game.kernel().services().get(Values.class);
        tracker = game.services().trackers().tracker(Id.of("fishing_lootshare"));
        game.services().triggers().listen(Id.of("fishing.lootshare_result"), results::add);
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        var settings = game.kernel().settings();
        settings.set(SeaCreatureAlerts.TITLE, false);
        settings.set(SeaCreatureAlerts.SOUND, false);
        settings.set(SeaCreatureSpecies.FIRST_ALERT, false);
        settings.set(RareHighlight.OTHERS_TITLE, false);
        settings.set(RareHighlight.OTHERS_SOUND, false);
        settings.set(LootshareRange.HELPER, true);
        settings.set(LootshareRange.MISSED_ALERT, true);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void island(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    /** Diana profit and the drop alerts tell a shared drop from an own one by this, whether the range helper is on or not. */
    @Test
    void aShareIsToldOnceWithTheRangeHelperOff() {
        var received = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("fishing.lootshare_received"), received::add);
        chat(SHARE);
        assertEquals(1, received.size());
        game.kernel().settings().set(Setting.toggle("fishing.lootshare.enabled", true), false);
        game.kernel().features().refresh();
        game.ticks(2);
        chat(SHARE);
        assertEquals(2, received.size());
        assertEquals(Map.of("matched", false, "distance", -1.0), received.getLast());
        assertEquals(1, tracker.session("shared"), "the helper that is off counts nothing");
        island("dungeon");
        chat(SHARE);
        assertEquals(2, received.size());
    }

    private void read(int distance, String kind) {
        List<Facts.SeenEntity> rows = new ArrayList<>();
        if (kind != null) rows.add(new Facts.SeenEntity(2, kind, null, 0, 64, 0, .6, 2.9));
        if (!Facts.SeenEntity.DEAD.equals(kind)) rows.add(new Facts.SeenEntity(3, Facts.SeenEntity.NAME_TAG,
                "[Lv100] Thunder 8M/20M❤", 0, 67.4, 0, .5, 1.975));
        game.accept(new Facts.Entities("Me", distance, 64, 0, rows));
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    private void advance(int seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20 * seconds);
    }

    @Test
    void countsCreaturesNotPlayers() {
        List<Facts.SeenEntity> rows = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            rows.add(new Facts.SeenEntity(2 + 10 * i, Facts.SeenEntity.MOB, null, 0, 64, 30 * i, .6, 2.9));
            rows.add(new Facts.SeenEntity(3 + 10 * i, Facts.SeenEntity.NAME_TAG,
                    "[Lv100] Thunder 8M/20M❤", 0, 67.4, 30 * i, .5, 1.975));
        }
        game.accept(new Facts.Entities("Me", 20, 64, 0, rows));
        assertEquals(2L, values.get(LootshareRange.VISIBLE).orElseThrow());
        String card = LootshareRange.content(values).toString();
        assertTrue(card.contains("text=Creatures in range,") && card.contains("text=1/2,"), card);
    }

    @Test
    void liveRingCardExitAndMiss() {
        assertEquals(Element.EMPTY, LootshareRange.content(values));
        read(20, Facts.SeenEntity.MOB);
        assertEquals(0, shapes().size(), "well inside there is nothing to look at");
        read(24, Facts.SeenEntity.MOB);
        assertEquals(49, shapes().size());
        for (Shape shape : shapes().subList(0, 48)) assertFalse(((Shape.Line) shape).throughWalls());
        var label = (Shape.Label) shapes().getLast();
        assertEquals("6 m to spare", label.text());
        assertFalse(label.throughWalls());
        assertFalse(label.showDistance());
        assertTrue(values.get(LootshareRange.IN).orElseThrow());
        assertEquals(24., values.get(LootshareRange.DISTANCE).orElseThrow());
        assertEquals(Ui.card(Ui.header("Lootshare", Ui.value("In range", Tone.SUCCESS)), List.of(
                Ui.row("Thunder", "6 m to spare"), Ui.meter(24f / 30, Tone.SUCCESS), Ui.row("Health", "40%"))), LootshareRange.content(values));
        read(33, Facts.SeenEntity.MOB);
        read(33, Facts.SeenEntity.MOB);
        assertEquals(List.of("Leaving lootshare · Thunder 33 m"), lines);
        assertEquals(0x99C0CAF5, ((Shape.Line) shapes().getFirst()).argb());
        read(33, Facts.SeenEntity.DEAD);
        advance(4);
        assertTrue(results.isEmpty());
        advance(1);
        assertEquals(false, results.getFirst().get("received"));
        assertEquals(false, results.getFirst().get("in_range"));
        assertEquals("Missed lootshare · Thunder 33 m", lines.getLast());
        assertEquals(1, tracker.session("missed"));
    }

    @Test
    void aDamagedSavedBestIsReplaced() {
        tracker.setLabel("farthest", "far");
        read(20, Facts.SeenEntity.MOB);
        read(38, Facts.SeenEntity.DEAD);
        chat(SHARE);
        assertEquals("20.0", tracker.label("farthest").orElseThrow());
    }

    @Test
    void matchAndReset() {
        read(20, Facts.SeenEntity.MOB);
        read(38, Facts.SeenEntity.DEAD);
        chat(SHARE);
        advance(1);
        assertEquals(true, results.getFirst().get("received"));
        assertEquals(20., results.getFirst().get("distance"));
        assertEquals(1L, values.get(LootshareRange.SHARED).orElseThrow());
        assertEquals("20.0", tracker.label("farthest").orElseThrow());
        tracker.resetSession();
        advance(1);
        assertTrue(values.get(LootshareRange.FARTHEST).isEmpty());
        assertEquals(Element.EMPTY, LootshareRange.content(values));
    }

    /** Turning the built-in notice off is what a player with an own rule for it does. */
    @Test
    void callsStillFireForOwnRulesWithTheNoticeOff() {
        List<Map<String, Object>> calls = new ArrayList<>();
        game.services().triggers().listen(Id.of("fishing.lootshare_called"), calls::add);
        game.kernel().settings().set(LootshareRange.CALL_ALERT, false);
        read(20, Facts.SeenEntity.MOB);
        chat("Party > Finch: LS");
        assertEquals("Thunder", calls.getFirst().get("name"));
        assertEquals(List.of(), game.alerts());
    }

    @Test
    void callsAndExcludedIsland() {
        chat(SHARE);
        assertEquals(1, tracker.session("unmatched"));
        read(20, Facts.SeenEntity.MOB);
        chat("Party > Finch: LS");
        chat("Party > [MVP+] Finch: Lootshare!");
        assertEquals(List.of("title Lootshare · Thunder in range"), game.alerts());
        island("dungeon");
        read(20, Facts.SeenEntity.MOB);
        chat(SHARE);
        assertEquals(1, tracker.session("unmatched"));
        assertTrue(shapes().isEmpty());
    }

    @Test
    void severalBodiesOneLabelAndCachedGeometry() {
        game.kernel().settings().set(LootshareRange.RINGS, 3L);
        List<Facts.SeenEntity> rows = new ArrayList<>();
        for (int x : List.of(24, 26, 28, 35)) {
            rows.add(new Facts.SeenEntity(x, Facts.SeenEntity.MOB, null, x, 64, 0, .6, 2.9));
            rows.add(new Facts.SeenEntity(x + 1, Facts.SeenEntity.NAME_TAG,
                    "[Lv100] Thunder 8M/20M❤", x, 67.4, 0, .5, 1.975));
        }
        game.accept(new Facts.Entities("Me", 0, 64, 0, rows));
        assertEquals(145, shapes().size());
        assertEquals(3L, values.get(LootshareRange.INSIDE).orElseThrow());
        Shape first = shapes().getFirst();
        game.accept(new Facts.Entities("Me", 1, 64, 0, rows));
        assertSame(first, shapes().getFirst());
        game.kernel().settings().set(LootshareRange.COLOR_INSIDE, "123456");
        assertEquals(0xff123456, ((Shape.Line) shapes().getFirst()).argb());
        game.kernel().settings().set(LootshareRange.RADIUS, 12.0);
        assertFalse(values.get(LootshareRange.IN).orElseThrow());
        assertTrue(lines.isEmpty());
    }

    @Test
    void confirmedBeyondRangeIsNeverMissed() {
        read(34, Facts.SeenEntity.MOB);
        read(34, Facts.SeenEntity.DEAD);
        chat(SHARE);
        advance(6);
        assertEquals(34., values.get(LootshareRange.FARTHEST).orElseThrow());
        assertEquals(0, tracker.session("missed"));
        assertTrue(lines.isEmpty());
        assertEquals(false, results.getFirst().get("in_range"));
        assertEquals(true, results.getFirst().get("received"));
    }

    @Test
    void bodyRequiredAndSwitchesClearImmediately() {
        read(20, null);
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(LootshareRange.TARGET).isEmpty());
        read(24, Facts.SeenEntity.MOB);
        game.ticks(1);
        assertEquals(49, shapes().size());
        game.kernel().settings().set(LootshareRange.RING, false);
        assertTrue(shapes().isEmpty());
        read(24, Facts.SeenEntity.MOB);
        game.kernel().settings().set(LootshareRange.RING, true);
        assertEquals(49, shapes().size());
        game.kernel().settings().set(Setting.toggle("fishing.lootshare.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(shapes().isEmpty());
    }

    @Test
    void theCardCountsCreaturesNotPlayers() {
        String tag = "[Lv100] Thunder 8M/20M\u2764";
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new Facts.SeenEntity(2, Facts.SeenEntity.MOB, null, 5, 64, 0, .6, 2.9),
                new Facts.SeenEntity(3, Facts.SeenEntity.NAME_TAG, tag, 5, 67.4, 0, .5, 1.975),
                new Facts.SeenEntity(4, Facts.SeenEntity.MOB, null, 40, 64, 0, .6, 2.9),
                new Facts.SeenEntity(5, Facts.SeenEntity.NAME_TAG, tag, 40, 67.4, 0, .5, 1.975))));
        String card = LootshareRange.content(values).toString();
        assertTrue(card.contains("Creatures in range") && card.contains("text=1/2"), card);
    }
}
