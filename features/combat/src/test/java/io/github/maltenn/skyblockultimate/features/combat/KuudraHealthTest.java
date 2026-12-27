package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.KuudraHealth.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class KuudraHealthTest {
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private long seconds;
    private final List<Map<String, Object>> spotted = new ArrayList<>();
    private final List<Map<String, Object>> steps = new ArrayList<>();

    @BeforeEach
    void setup(@TempDir Path dir) {
        game = ReplayHarness.withServices(dir, () -> Instant.ofEpochSecond(seconds),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().services().get(Settings.class);
        values = game.kernel().services().get(Values.class);
        game.services().triggers().listen(Id.of("combat.kuudra_boss_spotted"), spotted::add);
        game.services().triggers().listen(Id.of("combat.kuudra_boss_step"), steps::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("kuudra");
    }

    @AfterEach
    void clean() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private SeenEntity boss(int id, double x, Double hp) {
        return new SeenEntity(id, SeenEntity.BODY, "minecraft:magma_cube", x, 64, 0,
                15, 15, null, 10L, hp, hp == null ? null : 1024d);
    }

    private void scan(SeenEntity... big) {
        var bodies = new ArrayList<>(List.of(big));
        bodies.add(new SeenEntity(1, SeenEntity.BODY, "minecraft:magma_cube", 1, 64, 0,
                2, 2, null, 1L, 50d, 50d));
        game.accept(new Facts.Entities("Me", 0, 64, 0, bodies));
    }

    private List<Shape> shapes() {
        return List.copyOf(game.services().worldShapes().shapes());
    }

    private void cleared() {
        for (var key : List.of(HEALTH, MAX_HEALTH, MAX_EXACT, PERCENT, DPS, TIME_TO_KILL, SEEN, DISTANCE, TIER)) {
            assertTrue(values.get(key).isEmpty(), key.toString());
        }
        assertEquals(Element.EMPTY, content(values));
        assertTrue(shapes().isEmpty());
        assertFalse(game.session().mobs().watchedBodies().contains("minecraft:magma_cube"));
    }

    @Test
    void fullFightAndExit() {
        assertTrue(game.session().mobs().watchedBodies().contains("minecraft:magma_cube"));
        settings.set(ALERT_PERCENT, 50L);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of(" \u23E3 Kuudra's Hollow (T5)"))));
        assertEquals(5L, values.get(TIER).orElseThrow());
        scan();
        assertEquals(Element.EMPTY, content(values));
        scan(boss(2, 80, 100_000d));
        seconds = 2;
        scan(boss(2, 80, 40_000d));
        scan(boss(2, 80, 40_000d));
        assertEquals(40_000L, values.get(HEALTH).orElseThrow());
        assertEquals(100_000L, values.get(MAX_HEALTH).orElseThrow());
        assertFalse(values.get(MAX_EXACT).orElseThrow());
        assertEquals(40.0, values.get(PERCENT).orElseThrow());
        assertEquals(30_000L, values.get(DPS).orElseThrow());
        assertEquals(2L, values.get(TIME_TO_KILL).orElseThrow());
        assertTrue(values.get(SEEN).orElseThrow());
        assertEquals(80.4, values.get(DISTANCE).orElseThrow());
        assertEquals(List.of(Map.of("distance", 80.4, "tier", 5L)), spotted);
        assertEquals(List.of(Map.of("percent", 75L, "health", 40_000L, "tier", 5L),
                Map.of("percent", 50L, "health", 40_000L, "tier", 5L)), steps);
        assertEquals(1, Collections.frequency(game.alerts(), "title Kuudra 40%"));
        assertEquals(2, shapes().size());
        var outline = assertInstanceOf(Shape.Outline.class, shapes().getFirst());
        assertFalse(outline.throughWalls());
        assertEquals(Box.around(new Vec3(80, 64, 0), 15, 15).grow(0.2), outline.box());
        var label = assertInstanceOf(Shape.Label.class, shapes().getLast());
        assertEquals("Kuudra 40%", label.text());
        assertFalse(label.throughWalls());
        assertFalse(label.showDistance());
        assertTrue(label.position().y() > outline.box().max().y());
        String card = content(values).toString();
        for (String part : List.of("40k/~100k", "30k", "2s", "Kuudra T5")) assertTrue(card.contains(part), card);
        seconds = 11;
        scan();
        assertTrue(shapes().isEmpty());
        assertFalse(values.get(SEEN).orElseThrow());
        assertTrue(values.get(DISTANCE).isEmpty());
        assertEquals(40_000L, values.get(HEALTH).orElseThrow());
        assertTrue(content(values).toString().contains("Out of sight"));
        seconds = 12;
        scan();
        for (var key : List.of(HEALTH, MAX_HEALTH, MAX_EXACT, PERCENT, DPS, TIME_TO_KILL)) {
            assertTrue(values.get(key).isEmpty());
        }
        scan(boss(3, 80, 40_000d));
        assertEquals(1, spotted.size());
        assertEquals(2, steps.size());
        assertEquals(1, Collections.frequency(game.alerts(), "title Kuudra 40%"));
        location("hub");
        cleared();
    }

    @Test
    void theInfernalLairShowsKuudrasOwnHealth() {
        settings.set(STYLE, "numbers");
        settings.set(ALERT_PERCENT, 10L);
        scan(boss(2, 80, 100_000d));
        scan(boss(2, 80, 20_000d));
        assertTrue(values.get(LAIR_HEALTH).isEmpty(), "Only on Infernal");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of(" \u23E3 Kuudra's Hollow (T5)"))));
        scan(boss(2, 80, 25_001d));
        assertTrue(values.get(LAIR_HEALTH).isEmpty());
        seconds = 2;
        scan(boss(2, 80, 12_500d));
        assertEquals(120_000_000L, values.get(LAIR_HEALTH).orElseThrow());
        assertEquals(50.0, values.get(LAIR_PERCENT).orElseThrow());
        assertEquals(12.5, values.get(PERCENT).orElseThrow(), "The shown health stays readable for rules");
        assertEquals("Kuudra 120M/240M", ((Shape.Label) shapes().getLast()).text());
        String card = content(values).toString();
        for (String part : List.of("50% HP", "120M/240M")) assertTrue(card.contains(part), card);
        assertTrue(values.get(DPS).isEmpty(), "Damage before the lair is of another measure");
        seconds = 4;
        scan(boss(2, 80, 10_500d));
        assertEquals(9_600_000L, values.get(DPS).orElseThrow(), "Team damage in the same measure");
        scan(boss(2, 80, 5_000d));
        assertEquals(List.of(), game.alerts(), "The card says 20%");
        scan(boss(2, 80, 2_000d));
        assertEquals(List.of("title Kuudra 8%"), game.alerts());
        location("hub");
        assertTrue(values.get(LAIR_HEALTH).isEmpty());
        assertTrue(values.get(LAIR_PERCENT).isEmpty());
    }

    @Test
    void settingsRefreshWithoutAnotherScan() {
        scan(boss(2, 80, 100_000d));
        var before = shapes();
        scan(boss(2, 80.04, 100_000d));
        assertEquals(before, shapes());
        settings.set(STYLE, "numbers");
        assertEquals("Kuudra 100k/~100k", ((Shape.Label) shapes().getLast()).text());
        settings.set(COLOR, "FF112233");
        assertEquals(0xFF112233, ((Shape.Outline) shapes().getFirst()).argb());
        settings.set(BOX, false);
        assertEquals(1, shapes().size());
        settings.set(LABEL, false);
        assertTrue(shapes().isEmpty());
        settings.set(HUD, false);
        assertEquals(Element.EMPTY, content(values));
        settings.set(BOX, true);
        assertEquals(1, shapes().size());
        settings.set(Setting.toggle("combat.kuudra_health.enabled", true), false);
        game.kernel().features().refresh();
        cleared();
    }

    @Test
    void phaseNeedsNoSuppliesHelperAndArrivalResetsTheRun() {
        var supplies = Setting.toggle("combat.kuudra_supplies.enabled", true);
        game.accept(new Facts.Chat(GameText.of("[NPC] Elle: The ballista is ready!"), false));
        scan(boss(2, 80, 100_000d));
        assertTrue(content(values).toString().contains(Ui.row("Phase", "DPS").toString()));
        settings.set(supplies, false);
        game.kernel().features().refresh();
        game.ticks(1);
        assertTrue(content(values).toString().contains(Ui.row("Phase", "DPS").toString()));
        settings.set(supplies, true);
        game.kernel().features().refresh();
        assertTrue(content(values).toString().contains(Ui.row("Phase", "DPS").toString()));
        game.accept(new Facts.Chat(GameText.of("KUUDRA DOWN!"), false));
        game.accept(new Facts.Chat(GameText.of("[NPC] Elle: " + KuudraPrePatterns.START.examples().getFirst()), false));
        assertEquals(Element.EMPTY, content(values));
        assertTrue(shapes().isEmpty());
        scan(boss(2, 80, 50_000d));
        assertEquals(50_000L, values.get(MAX_HEALTH).orElseThrow());
        assertEquals(2, spotted.size());
        assertEquals(-1L, spotted.getLast().get("tier"));
    }

    @Test
    void oldRecordingAndFailedReader() {
        scan(boss(2, 80, null));
        assertEquals(1, shapes().size());
        assertInstanceOf(Shape.Outline.class, shapes().getFirst());
        assertTrue(values.get(SEEN).orElseThrow());
        assertTrue(values.get(HEALTH).isEmpty());
        assertTrue(values.get(PERCENT).isEmpty());
        game.session().mobs().bodiesAvailable(false);
        scan();
        assertTrue(shapes().isEmpty());
        assertTrue(content(values).toString().contains("Cannot find Kuudra right now"));
    }
}
