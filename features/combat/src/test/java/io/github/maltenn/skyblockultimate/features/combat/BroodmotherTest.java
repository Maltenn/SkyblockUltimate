package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.Broodmother.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class BroodmotherTest {
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        settings.set(Broodmother.ARRIVAL, true);
        settings.set(AreaBosses.TITLE, true);
        settings.set(AreaBosses.SOUND, true);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("combat_1");
        profile(1);
        board("m1A", "Spider's Den");
    }

    private void profile(int n) {
        game.accept(new Facts.Chat(GameText.of("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b1" + n), false));
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void board(String server, String line) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 " + server), GameText.of(line))));
    }

    private void tab(String word) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                List.of(GameText.of("Info"), GameText.of("Broodmother: " + word))));
    }

    private void advance(long seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(21);
    }

    private List<Map<String, Object>> listen(String key) {
        var result = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of(key), result::add);
        return result;
    }

    private long alerts(String part) {
        return game.alerts().stream().filter(s -> s.contains(part)).count();
    }

    @AfterEach
    void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    @Test
    void aTabBeforeTheNewSidebarBelongsToTheNewServer() {
        tab("Dormant");
        game.accept(new Facts.Location("mini13DV", "SKYBLOCK", null, "combat_1", null));
        tab("Alive");
        board("m13DV", "Spider's Den");
        assertEquals("alive", values.get(STAGE).orElseThrow());
        assertEquals(1L, values.get(SPAWNS_TOTAL).orElseThrow());
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "combat_1", null));
        board("m1A", "Spider's Den");
        assertEquals("dormant", values.get(STAGE).orElseThrow());
    }

    @Test
    void arrivalAndUnknown() {
        var stages = listen("broodmother.stage");
        tab("Dormant");
        assertEquals(false, values.get(EXACT).orElseThrow());
        tab("Unknown");
        advance(90);
        assertEquals(30L, values.get(LATEST).orElseThrow());
        tab("Soon");
        assertEquals(1, alerts("Broodmother · Dormant · 1:30–2:00"));
        assertEquals(Map.of("previous", "dormant", "stage", "soon", "exact", true, "source", "tab"), stages.getLast());
        assertEquals(2, stages.size());
        board("m1A", "Broodmother: Alive!");
        assertEquals("soon", values.get(STAGE).orElseThrow());
    }

    @Test
    void twoCyclesThenMeasuredWarning() {
        tab("Alive!");
        for (int i = 0; i < 2; i++) {
            for (var stage : BroodStage.values()) {
                advance(10);
                tab(stage.label());
            }
        }
        assertEquals(5L, values.get(LEARNED_STAGES).orElseThrow());
        assertEquals(50L, values.get(CYCLE_SECONDS).orElseThrow());
        var soon = listen("broodmother.soon");
        var old = listen("area_boss.spawning");
        long titles = alerts("title Broodmother soon");
        long sounds = alerts("sound WARNING");
        for (String stage : List.of("Slain", "Dormant", "Soon")) {
            advance(10);
            tab(stage);
        }
        assertTrue(values.get(PRECISE).orElseThrow());
        advance(8);
        assertTrue(soon.isEmpty());
        advance(1);
        assertEquals(30L, soon.getFirst().get("latest"));
        advance(1);
        tab("Awakening");
        advance(10);
        tab("Imminent");
        advance(11);
        assertEquals(Ui.card("Bosses", Ui.row("Broodmother", "in 0:02", Tone.WARNING)), AreaBosses.content(values));
        assertEquals(1, old.size());
        assertEquals(1, soon.size());
        assertEquals(titles + 1, alerts("title Broodmother soon"));
        assertEquals(sounds + 1, alerts("sound WARNING"));
        settings.set(LEARN, false);
        assertFalse(values.get(PRECISE).orElseThrow());
        assertEquals(19L, values.get(LATEST).orElseThrow());
    }

    @Test
    void sidebarAndQuietNest() {
        board("m1A", "Broodmother: Alive!");
        assertEquals("alive", values.get(STAGE).orElseThrow());
        assertEquals("sidebar", values.get(SOURCE).orElseThrow());
        settings.set(SLAIN_LINE, true);
        advance(2);
        tab("Slain");
        assertEquals(0, alerts("Broodmother slain"));
        advance(11);
        tab("Alive!");
        advance(5);
        tab("Slain");
        assertEquals(1, alerts("Broodmother slain · alive 0:05"));
    }

    private void body(int distance) {
        game.accept(new Facts.Entities("Me", 0, 0, 0, List.of(new SeenEntity(7, SeenEntity.NAME_TAG,
                "[Lv12] Broodmother 3,200/6,000❤", distance, 1, 0, 0, 0))));
        advance(1);
    }

    private void death() {
        game.kernel().events().post(new MobDied(7, "Broodmother", OptionalLong.of(6000), List.of(), false));
    }

    @Test
    void bodyAndHistory() {
        var slain = listen("broodmother.slain");
        settings.set(MOB, false);
        body(3);
        assertTrue(values.get(HP).isEmpty());
        settings.set(MOB, true);
        body(4);
        assertEquals(3200L, values.get(HP).orElseThrow());
        assertEquals("mob", values.get(SOURCE).orElseThrow());
        assertEquals(Ui.card("Bosses", Ui.row("Broodmother", "Alive · 3.2k/6k", Tone.SUCCESS)), AreaBosses.content(values));
        death();
        tab("Slain");
        assertEquals(1L, values.get(KILLS_NEAR_TOTAL).orElseThrow());
        assertEquals(true, slain.getFirst().get("near"));
        assertEquals(0, alerts("Broodmother slain"));
        assertTrue(values.get(FASTEST_SECONDS).isEmpty());
        profile(2);
        assertEquals(0L, values.get(KILLS_TOTAL).orElseThrow());
        profile(1);
        assertEquals(1L, values.get(KILLS_TOTAL).orElseThrow());
    }

    @Test
    void directDeathAndLateSlainCountOnce() {
        body(51);
        death();
        advance(31);
        assertEquals(0L, values.get(KILLS_TOTAL).orElseThrow());
        body(2);
        death();
        advance(30);
        assertTrue(values.get(STAGE).isEmpty());
        assertTrue(values.get(HP).isEmpty());
        assertEquals(1L, values.get(KILLS_NEAR_TOTAL).orElseThrow());
        tab("Slain");
        assertEquals(1L, values.get(KILLS_TOTAL).orElseThrow());
        game.accept(new Facts.Entities("Me", 0, 0, 0, List.of(new SeenEntity(8, SeenEntity.NAME_TAG,
                "[Lv12] Broodmother 6,000/6,000❤", 2, 1, 0, 0, 0))));
        advance(1);
        assertEquals(2L, values.get(SPAWNS_TOTAL).orElseThrow());
    }

    @Test
    void visitsAndIslandGate() {
        settings.set(ARRIVAL, false);
        tab("Soon");
        assertEquals(0, alerts("Broodmother ·"));
        board("m2B", "Spider's Den");
        assertTrue(values.get(STAGE).isEmpty());
        settings.set(ARRIVAL, true);
        advance(15);
        board("m1A", "Spider's Den");
        assertEquals("restored", values.get(SOURCE).orElseThrow());
        assertEquals(75L, values.get(LATEST).orElseThrow());
        assertEquals(1, alerts("from your last visit"));
        location("combat_3");
        tab("Alive!");
        assertTrue(values.get(STAGE).isEmpty());
        assertTrue(values.get(LATEST).isEmpty());
    }

    @Test
    void firstImminentHandsOffBeforeAreaBosses() {
        var old = listen("area_boss.spawning");
        var soon = listen("broodmother.soon");
        settings.set(AreaBosses.CHAT, true);
        tab("Imminent");
        advance(1);
        assertEquals(1, old.size());
        assertEquals(1, soon.size());
        assertEquals(1, alerts("title Broodmother soon"));
        assertEquals(1, alerts("sound WARNING"));
        assertEquals(1, alerts("Broodmother spawns in 0:00–0:30"));
        tab("Alive!");
        assertEquals(1, alerts("title Broodmother spawned"));
        assertEquals(1, alerts("sound MOB"));
        assertEquals(0, alerts("Broodmother · Alive"));
    }

    @Test
    void noLearningAndNoQuietOverride() {
        settings.set(LEARN, false);
        settings.set(SLAIN_LINE, true);
        settings.set(NEST_QUIET, false);
        board("m1A", "Broodmother: Alive!");
        for (int i = 0; i < 2; i++) {
            for (var stage : BroodStage.values()) {
                advance(6);
                tab(stage.label());
            }
        }
        settings.set(LEARN, true);
        assertTrue(values.get(CYCLE_SECONDS).isEmpty());
        assertEquals(0L, values.get(LEARNED_STAGES).orElseThrow());
        assertEquals(2, alerts("Broodmother slain"));
        assertEquals(6L, values.get(FASTEST_SECONDS).orElseThrow());
    }

    /** Live the stage stands under the Area line (recording 2026-12-17). */
    @Test
    void stageUnderTheArea() {
        var stages = listen("broodmother.stage");
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"),
                GameText.of("Area: Spider's Den"), GameText.of(" Broodmother: Awakening"))));
        assertEquals("awakening", stages.getLast().get("stage"));
    }
}
