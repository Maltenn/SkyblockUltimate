package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.RiftGecko.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.core.alert.ClientOutput;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class RiftGeckoTest {
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private long now;
    private final List<Object> lines = new ArrayList<>(), sounds = new ArrayList<>(), titles = new ArrayList<>();
    private final List<Id> events = new ArrayList<>();

    @BeforeEach
    void boot(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                m.features().stream().filter(f -> f.id().equals(Id.of("world.rift_gecko"))).toList()))
                .toArray(ModuleDescriptor[]::new);
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), modules);
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        game.services().alerts().setOutput(new ClientOutput() {
            @Override public void chat(String text) {
                // The settings check after each test pastes nonsense into the imports, and they answer.
                if (!text.contains("in that text")) fail(text);
            }
            @Override public void sound(Alerts.Sound sound) { sounds.add(sound); }
        });
        values.observe(Id.of("sbu.alert.line"), v -> v.ifPresent(lines::add));
        values.observe(Id.of("sbu.alert.title"), v -> v.ifPresent(titles::add));
        for (var id : List.of(UP, LOST, LOW, REVIVED)) game.services().triggers().listen(id, m -> events.add(id));
        warp(1);
    }

    @AfterEach
    void clean() { assertEquals(List.of(), game.errors()); }

    private void warp(int profile) {
        game.warp("mini1A", "rift", profile == 1 ? "Apple" : "Banana",
                "00000000-0000-0000-0000-00000000000" + profile);
    }

    private void area(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("\u23e3 " + name))));
    }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }

    private void chamber() { area("Time Chamber"); }

    private void sidebar(String time) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("\u23e3 Time Chamber"),
                GameText.of("TIME SLICED!"), GameText.of("Big damage in: " + time))));
    }

    private void bar(int combo, int green) {
        String plain = "[⬛⬛⬛⬜⬜ x" + combo + " ⬜⬜⬜⬜⬜]";
        String formatted = "§a" + plain.substring(0, green + 1) + "§c" + plain.substring(green + 1);
        game.accept(new Facts.Chat(new GameText(plain, formatted), true));
    }

    private void mobs(String... tags) {
        var seen = new ArrayList<SeenEntity>();
        int id = 0;
        for (String tag : tags) {
            id += 4;
            seen.add(new SeenEntity(100 + id, SeenEntity.NAME_TAG, "[Lv10] " + tag, id, 66, 0, .5, 2));
            seen.add(new SeenEntity(id, SeenEntity.MOB, null, id, 64, 0, 2, 2));
            seen.add(new SeenEntity(id, SeenEntity.BODY, "minecraft:player", id, 64, 0, 2, 2,
                    "npc", 0L, 108., 250.));
        }
        game.accept(new Facts.Entities("Me", 0, 64, 0, seen));
    }

    private void menu() {
        var menu = new Menu("", "Modifiers", Optional.empty(), 54, List.of(
                new MenuItem(19, "minecraft:lime_stained_glass", Optional.empty(), 1, "", List.of()),
                new MenuItem(25, "minecraft:lime_stained_glass_pane", Optional.empty(), 1, "", List.of())));
        game.kernel().events().post(new MenuChanged(Optional.of(menu), Optional.empty()));
    }

    @Test
    void areaParticipationAndMarks() {
        area("Continuum");
        assertFalse(game.session().mobs().wanted());
        bar(3, 4);
        bar(3, 2);
        assertTrue(values.get(COMBO).isEmpty());
        assertTrue(titles.isEmpty());
        chamber();
        assertTrue(game.session().mobs().wanted());
        chat("Revival");
        game.accept(new Facts.Chat(GameText.of("[⬜⬜⬜⬜⬜ x1 ⬜⬜⬜⬜⬜]"), true));
        assertTrue(values.get(COMBO).isEmpty());
        bar(1, 0);
        assertTrue(values.get(COMBO).isEmpty());
        mobs("? Sun Gecko 250❤", "Sun Gecko? 200❤", "Sun Gecko 140❤");
        var shapes = game.services().worldShapes();
        assertEquals(2, shapes.shapes().size());
        SafeMarks.words(game, "Copy", "Copy");
        assertEquals(140L, values.get(HEALTH).orElseThrow());
        assertTrue(values.get(GeckoCard.KEY).isEmpty());
        settings.set(REAL, true);
        assertEquals(3, shapes.shapes().size());
        for (var mark : shapes.shapes()) assertFalse(((Shape.Outline) mark).throughWalls());
        settings.set(FAKES, false);
        assertEquals(1, shapes.shapes().size());
        game.kernel().events().post(new EntityAttacked(12, new Vec3(12, 64, 0), now));
        assertTrue(values.get(GeckoCard.KEY).isPresent());
        mobs("Sun Gecko");
        assertEquals(108L, values.get(HEALTH).orElseThrow());
        settings.set(CARD, false);
        assertTrue(values.get(GeckoCard.KEY).isEmpty());
        settings.set(CARD, true);
        assertTrue(values.get(GeckoCard.KEY).isPresent());
        now += 5000;
        game.ticks(5);
        assertTrue(values.get(GeckoCard.KEY).isEmpty());
        assertTrue(values.get(HEALTH).isEmpty());
        assertTrue(shapes.shapes().isEmpty());
        area("Continuum");
        assertFalse(game.session().mobs().wanted());
    }

    @Test
    void menuAndBoundedChat() {
        chamber();
        menu();
        bar(3, 4);
        mobs("Sun Gecko 20❤");
        assertEquals(1L, values.get(MODS).orElseThrow());
        assertEquals(270L, values.get(HEALTH).orElseThrow());
        mobs("Sun Gecko 180❤");
        assertEquals(List.of(REVIVED), events);
        assertEquals(180L, values.get(HEALTH).orElseThrow());
        assertEquals(500L, values.get(MAX).orElseThrow());
        chat(" ".repeat(27) + "ACTIVE MODIFIERS!");
        chat("  Combo Maniac");
        chat("  Culmination");
        chat("  Time Sliced");
        chat("▬".repeat(64));
        chat("Collective");
        menu();
        sidebar("2m 59s");
        assertEquals(3L, values.get(MODS).orElseThrow());
        assertEquals(5L, values.get(HITS).orElseThrow());
        sidebar("2m 30s");
        assertEquals(6L, values.get(HITS).orElseThrow());
        chat("ACTIVE MODIFIERS!");
        chat("Combo Manic");
        now += 2000;
        game.ticks(5);
        chat("Culmination");
        assertEquals(1L, values.get(MODS).orElseThrow());
        chat("ACTIVE MODIFIERS!");
        for (int i = 0; i < 12; i++) chat("other");
        chat("Revival");
        assertEquals(0L, values.get(MODS).orElseThrow());
    }

    @Test
    void cuesAndSettings() {
        chamber();
        var lost = new ArrayList<Object>();
        game.services().triggers().listen(LOST, fields -> lost.add(fields.get("combo")));
        bar(2, 5);
        bar(3, 3);
        bar(3, 1);
        assertEquals(List.of("Hit now · ×3"), titles);
        assertEquals(List.of(Alerts.Sound.WARNING), sounds);
        assertEquals(List.of(UP, LOW), events);
        assertEquals(10L, values.get(LEFT).orElseThrow());
        settings.set(SOUND, false);
        settings.set(WARN, 4L);
        game.services().setInventory(test -> test.test(TimiteSignalsTest.item("TIME_KNIFE")));
        bar(3, 5);
        bar(3, 4);
        assertEquals("Throw a shuriken · ×3", titles.getLast());
        assertEquals(1, sounds.size());
        settings.set(CUE, false);
        bar(3, 5);
        bar(3, 3);
        bar(1, 0);
        assertEquals(2, titles.size());
        assertEquals(LOST, events.getLast());
        assertEquals(List.of(3L), lost);
        assertTrue(values.get(HITS).isEmpty());
    }

    @Test
    void crossingAndWarp() {
        chamber();
        menu();
        bar(3, 4);
        sidebar("3m");
        sidebar("31s");
        sidebar("30s");
        sidebar("29s");
        bar(3, 2);
        assertEquals(List.of("Damage grows in 30s"), lines);
        warp(1);
        events.clear();
        titles.clear();
        lines.clear();
        sounds.clear();
        chamber();
        bar(3, 2);
        sidebar("29s");
        assertEquals(1L, values.get(MODS).orElseThrow());
        assertEquals(29L, values.get(SECONDS).orElseThrow());
        assertTrue(events.isEmpty());
        assertTrue(titles.isEmpty());
        assertTrue(lines.isEmpty());
        assertTrue(sounds.isEmpty());
        warp(2);
        chamber();
        bar(3, 2);
        assertTrue(values.get(MODS).isEmpty());
        settings.set(DEADLINE, false);
        sidebar("31s");
        sidebar("28s");
        assertTrue(lines.isEmpty());
    }
}
