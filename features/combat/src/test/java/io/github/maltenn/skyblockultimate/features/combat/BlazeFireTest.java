package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class BlazeFireTest {
    private ReplayHarness game;
    private List<String> lines;
    private Settings settings;
    private Values values;
    private long millis;
    private final List<String> events = new ArrayList<>();

    @BeforeEach
    void setup(@TempDir Path dir) {
        game = ReplayHarness.withServices(dir, () -> Instant.ofEpochMilli(millis),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        lines = Lines.of(game);
        settings = game.kernel().services().get(Settings.class);
        values = game.kernel().services().get(Values.class);
        for (var suffix : List.of("pillar", "pillar_urgent", "pillar_broken", "pillar_missed", "pits", "in_pit")) {
            game.services().triggers().listen(Id.of("slayer.fire_" + suffix), data -> events.add(suffix));
        }
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("crimson_isle");
    }

    @AfterEach
    void clean() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void quest(boolean active) {
        var lines = new ArrayList<>(List.of("Purse: 1,000"));
        if (active) lines.addAll(List.of("Slayer Quest", "Inferno Demonlord III"));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), lines.stream().map(GameText::of).toList()));
    }

    private void read(int health, int x, String pillar) {
        var entities = new ArrayList<>(List.of(
                new SeenEntity(1, SeenEntity.MOB, null, 10, 64, 0, .6, 2.9),
                new SeenEntity(2, SeenEntity.NAME_TAG, "☠ Inferno Demonlord " + health + "M/45M❤",
                        10, 67.4, 0, .5, 1.975),
                new SeenEntity(3, SeenEntity.NAME_TAG, "Spawned by: Me", 10, 66.8, 0, .5, 1.975)));
        if (pillar != null) entities.add(new SeenEntity(4, SeenEntity.NAME_TAG, pillar, x, 68, 0, .5, 1.975));
        game.accept(new Facts.Entities("Me", 0, 64, 0, entities));
    }

    private void tick(long time) {
        millis = time;
        game.ticks(2);
    }

    private long alerts(String alert) {
        return Collections.frequency(game.alerts(), alert);
    }

    private void card(Tone tone, String... rows) {
        String card = BlazeFire.content(values, 5).toString();
        assertTrue(card.contains(tone.text().toString()), card);
        for (String row : rows) assertTrue(card.contains(row), card);
    }

    @Test
    void countdownAndOutcomes() {
        quest(true);
        read(45, 15, "7s 8 hits");
        assertEquals("Fire pillars and pits", game.hud().name(Id.of("combat.blaze_fire")));
        assertTrue(values.get(BlazeFire.PILLAR_OWN).orElseThrow());
        assertEquals(8L, values.get(BlazeFire.PILLAR_HITS).orElseThrow());
        assertEquals(1, alerts("title Fire pillar · 8 hits"));
        assertEquals(1, alerts("sound WARNING"));
        card(Tone.NEUTRAL, "Fire pillar", Ui.row("Hits to break", "8", Tone.NEUTRAL).toString());
        assertTrue(game.services().worldShapes().shapes().stream().anyMatch(s ->
                s instanceof Shape.Outline o && !o.throughWalls() && o.box().min().x() == 14.5));
        SafeMarks.check(game, 0xFFAA00, Tone.WARNING);
        tick(300);
        read(45, 15, "7s 8 hits");
        assertEquals(6.7, values.get(BlazeFire.PILLAR_SECONDS).orElseThrow());
        read(45, 15, "6s 8 hits");
        tick(1200);
        assertEquals(0, alerts("sound PING"));
        tick(1300);
        read(45, 15, "5s 8 hits");
        assertEquals(1, alerts("sound PING"));
        card(Tone.WARNING, "5.0s");
        read(45, 15, "3s 8 hits");
        tick(1700);
        card(Tone.DANGER, "Hit faster");
        read(45, 15, "2s 2 hits");
        read(45, 15, "2s 0 hits");
        assertEquals(1, Collections.frequency(lines, "Pillar broken"));
        assertEquals(2, alerts("sound WARNING"));
        read(45, 15, null);
        assertEquals(List.of("pillar", "pillar_urgent", "pillar_broken"), events);
        assertTrue(values.get(BlazeFire.PILLAR_SECONDS).isEmpty());
        read(45, 15, "1s 1 hit");
        read(45, 15, null);
        assertEquals("pillar_missed", events.getLast());
        assertEquals(1L, values.get(BlazeFire.PILLARS_BROKEN).orElseThrow());
        assertEquals(1L, values.get(BlazeFire.PILLARS_MISSED).orElseThrow());
    }

    @Test
    void gatesAndCleanup() {
        assertEquals(Element.EMPTY, BlazeFire.content(values, 5), "no pillar, no card");
        read(45, 10, "7s 8 hits");
        quest(true);
        read(45, 35, "7s 8 hits");
        assertTrue(events.isEmpty());
        assertEquals(0, alerts("title Fire pillar · 8 hits"));
        settings.set(BlazeFire.OTHERS, true);
        read(45, 35, "7s 8 hits");
        card(Tone.NEUTRAL, "Another player's pillar");
        assertFalse(values.get(BlazeFire.PILLAR_OWN).orElseThrow());
        assertEquals(List.of("pillar"), events);
        quest(false);
        assertTrue(values.get(BlazeFire.PILLAR_SECONDS).isEmpty());
        read(45, 1, "7s 8 hits");
        assertFalse(values.get(BlazeFire.PILLAR_OWN).orElseThrow());
        location("hub");
        assertTrue(values.get(BlazeFire.PILLAR_SECONDS).isEmpty());
    }

    @Test
    void healthWarning() {
        quest(true);
        read(45, 0, null);
        read(14, 0, null);
        assertEquals(List.of("pits"), events);
        assertEquals(1, alerts("title Fire pits · move"));
        card(Tone.DANGER, "Fire pits", "Move", "1.5s");
        tick(1500);
        assertEquals(0.0, values.get(BlazeFire.PITS_SECONDS).orElseThrow());
        quest(false);
        assertTrue(values.get(BlazeFire.PITS).isEmpty());
    }

    @Test
    void configurableBlocksAndRepeatLimit() {
        quest(true);
        settings.set(BlazeFire.PIT_BLOCKS, "minecraft:test");
        assertEquals(Set.of("minecraft:test"), game.session().mobs().watchedBlocks());
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(0, SeenEntity.BLOCK, "minecraft:test", 0, 63, 0, 0, 0))));
        card(Tone.DANGER, "You are in the fire");
        for (int time = 100; time <= 2000; time += 100) tick(time);
        assertEquals(0, alerts("title Out of the fire"));
        for (int time = 2100; time <= 3000; time += 100) tick(time);
        assertEquals(1, alerts("title Out of the fire"));
        assertEquals(2, alerts("sound WARNING"));
        tick(3100);
        assertEquals(3, alerts("sound WARNING"));
        // The title may be extended in place if the repeat runs before the clear on this tick.
        assertEquals("Out of the fire", values.get(
                io.github.maltenn.skyblockultimate.core.alert.AlertCenter.TITLE).orElseThrow());
        assertEquals(List.of("pits", "in_pit"), events);
        settings.set(BlazeFire.PIT_BLOCKS, "");
        assertTrue(game.session().mobs().watchedBlocks().isEmpty());
    }

    @Test
    void pitsNeedNoBossHighlight() {
        settings.set(io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("combat.boss_highlight.enabled", true), false);
        game.kernel().features().refresh();
        quest(true);
        read(45, 0, null);
        read(14, 0, null);
        assertEquals(List.of("pits"), events);
        assertEquals(1, alerts("title Fire pits · move"));
        assertTrue(values.get(BossHighlight.HEALTH).isEmpty());
    }
}
