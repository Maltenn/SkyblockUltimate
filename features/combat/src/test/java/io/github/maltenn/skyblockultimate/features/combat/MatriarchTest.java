package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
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

class MatriarchTest {
    private static final String BELLY = "Belly of the Beast";
    private static final String LAIR = "Matriarch's Lair";
    private static final String CUBS = "Your Matriarch Cubs attribute has granted you 1 additional Heavy Pearl!";
    private static final String DEATH = " ☠ You burned to death.";
    private static final String PREFIX = "combat.matriarch_";
    private final Map<String, List<Map<String, Object>>> events = new HashMap<>();
    private final List<String> lines = new ArrayList<>();
    private Instant now = Instant.parse("2026-12-21T22:46:00Z");
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().startsWith(PREFIX)) events.computeIfAbsent(id.value().substring(PREFIX.length()),
                    ignored -> new ArrayList<>()).add(fields);
        });
        values.observe(Id.of("sbu.alert.line"), line -> line.ifPresent(text -> lines.add(text.toString())));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mini1A", "crimson_isle");
        profile(1);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void location(String server, String mode) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, mode, null));
    }

    private void area(String server, String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 " + server), GameText.of("⏣ " + name))));
    }

    private void area(String name) {
        area("mini1A", name);
    }

    private void profile(int number) {
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b1" + number);
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void advance(long seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(21);
    }

    private Object value(String suffix) {
        return values.get(Id.of(PREFIX + suffix)).orElse(null);
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    private void read(int... heights) {
        var entities = new ArrayList<SeenEntity>();
        for (int y : heights) {
            for (int i = 0; i < 2; i++) {
                entities.add(new SeenEntity(y * 2 + i, SeenEntity.HEAD, "HEAVY_PEARL",
                        y - 64, y + i, 0, 1, 2, "hash", 1L));
            }
        }
        game.accept(new Facts.Entities("Me", 0, 64, 0, entities));
    }

    private void clear() {
        area(BELLY);
        read(64);
        read();
        advance(1);
        read();
        assertEquals("cleared", value("state"));
    }

    @Test
    void stackRouteThenExitBonusAndReset() {
        area(BELLY);
        assertNull(value("value_session"));
        game.prices().lowestBin("HEAVY_PEARL", 42);
        read(68, 64, 66);
        assertEquals("stack", value("pile_source"));
        assertEquals(3L, value("piles"));
        assertEquals(3, events.get("entered").getFirst().get("piles"));
        var outlines = shapes().stream().filter(Shape.Outline.class::isInstance).map(Shape.Outline.class::cast).toList();
        assertEquals(3, outlines.size());
        assertEquals(64.2, outlines.getFirst().box().center().y(), 0.001);
        assertEquals(0xC05AA9FF, outlines.getFirst().argb());
        assertEquals(0x7053D18B, outlines.getLast().argb());
        assertTrue(outlines.stream().noneMatch(o -> o.throughWalls() || o.filled()));
        var route = shapes().stream().filter(Shape.Line.class::isInstance).map(Shape.Line.class::cast).toList();
        assertEquals(3, route.size());
        assertEquals(new Vec3(0, 65, 0), route.getFirst().from());
        assertTrue(route.stream().allMatch(l -> !l.throughWalls() && l.argb() == 0xB05AA9FF));
        settings.set(Matriarch.ROUTE, false);
        assertEquals(3, shapes().size());
        settings.set(Matriarch.OUTLINE, false);
        assertTrue(shapes().isEmpty());
        read(66, 68);
        advance(1);
        read(66, 68);
        assertEquals(1L, value("pearls_session"));
        read();
        advance(1);
        read();
        read();
        assertEquals(3L, value("pearls_session"));
        assertEquals(126L, value("value_session"));
        assertEquals("cleared", value("state"));
        assertEquals(3, events.get("pearl").size());
        assertEquals(List.of(Map.of("pearls", 3L, "seconds", 2L)), events.get("done"));
        assertEquals(1, game.alerts().stream().filter("title Pearls done · exit"::equals).count());
        assertFalse(game.alerts().contains("sound PING"));
        area(LAIR);
        chat(CUBS);
        assertEquals(4L, value("pearls_today"));
        assertEquals(4L, value("pearls_session"));
        assertEquals(List.of(Map.of("count", 1L)), events.get("bonus"));
        area("Stronghold");
        area(LAIR);
        assertEquals(List.of("Heavy Pearls in 1h 13m"), lines);
        advance(11);
        chat(CUBS);
        assertEquals(4L, value("pearls_today"));
        advance(8100);
        advance(1);
        assertEquals(List.of(Map.of("reason", "reset")), events.get("ready"));
        assertEquals("Heavy Pearls ready", lines.getLast());
        assertEquals(2, lines.size());
        assertEquals(0L, value("pearls_today"));
        assertEquals("ready", value("state"));
    }

    @Test
    void slimeLossWithHeadsRemainingAndReentry() {
        area(BELLY);
        var head = new SeenEntity(1, SeenEntity.HEAD, "HEAVY_PEARL", 0, 64, 0, 1, 2);
        var slime = new SeenEntity(2, SeenEntity.BODY, "minecraft:slime", 0, 64, 0, 1, 1);
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(head, slime)));
        assertEquals("body", value("pile_source"));
        settings.set(Matriarch.SOUND, true);
        settings.set(Matriarch.DONE_TITLE, false);
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(head)));
        advance(1);
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(head)));
        assertEquals(1L, value("pearls_today"));
        assertTrue(game.alerts().contains("sound PING"), game.alerts().toString());
        assertFalse(game.alerts().contains("title Pearls done · exit"));
        area("Stronghold");
        area(BELLY);
        assertEquals("ready", value("state"));
        read(64);
        assertEquals("stack", value("pile_source"));
    }

    @Test
    void deathBeforeAndAfterAreaChange() {
        area(BELLY);
        advance(3);
        assertEquals(List.of(Map.of("piles", 0)), events.get("entered"));
        read(64);
        chat(DEATH);
        assertEquals("cooldown", value("state"));
        assertEquals(600L, value("ready_in"));
        assertTrue(shapes().isEmpty());
        area("Stronghold");
        advance(1);
        area(LAIR);
        assertEquals(List.of("Heavy Pearls in 9m 59s"), lines);
        area(BELLY);
        assertNull(value("ready_in"));
        area("Stronghold");
        advance(3);
        settings.set(Matriarch.COOLDOWN, 2L);
        chat(DEATH);
        assertEquals(120L, value("ready_in"));
        assertEquals(2, events.get("died").size());
        advance(120);
        assertEquals(List.of(Map.of("reason", "cooldown")), events.get("ready"));
        chat(DEATH);
        assertEquals("ready", value("state"));
    }

    @Test
    void deathAfterTheLastPearlStillWaitsForTheDailyReset() {
        clear();
        Object wait = value("ready_in");
        chat(DEATH);
        assertEquals(1, events.get("died").size());
        assertEquals("cleared", value("state"));
        assertEquals(wait, value("ready_in"));
    }

    @Test
    void noAlertsOnArrivalOrWhileAway() {
        clear();
        location("mini2B", "crimson_isle");
        area("mini2B", LAIR);
        assertTrue(lines.isEmpty());
        assertNull(value("piles"));
        location("mini3C", "hub");
        area("mini3C", BELLY);
        read(64);
        chat(CUBS);
        chat(DEATH);
        assertTrue(shapes().isEmpty());
        assertNull(value("in_belly"));
        advance(9000);
        location("mini1A", "crimson_isle");
        area(LAIR);
        advance(1);
        assertTrue(lines.isEmpty());
        assertEquals("ready", value("state"));
        assertFalse(events.containsKey("ready"));
    }

    @Test
    void leavingCancelsPendingPickupAndTextureChangesDoNotCount() {
        area(BELLY);
        var a = new SeenEntity(1, SeenEntity.HEAD, "texture:abc", 0, 64, 0, 1, 2);
        var b = new SeenEntity(2, SeenEntity.HEAD, "texture:abc", 0, 65, 0, 1, 2);
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(a, b)));
        assertEquals(0L, value("piles"));
        settings.set(Matriarch.TEXTURES, "foo, abc");
        assertEquals(1L, value("piles"));
        settings.set(Matriarch.TEXTURES, "");
        advance(2);
        assertEquals(0L, value("piles"));
        read(64);
        read();
        area("Stronghold");
        advance(4);
        chat(DEATH);
        assertNull(value("ready_in"));
        assertNull(value("belly_seconds"));
        assertNull(value("pile_source"));
        assertEquals(0L, value("pearls_session"));
        assertTrue(shapes().isEmpty());
        assertFalse(events.containsKey("done"));
    }

    @Test
    void lateFirstReadAndSilentReadyWhileDisabled() {
        clear();
        settings.set(Setting.toggle("combat.matriarch.enabled", true), false);
        game.kernel().features().refresh();
        area(LAIR);
        advance(9000);
        settings.set(Setting.toggle("combat.matriarch.enabled", true), true);
        game.kernel().features().refresh();
        assertEquals("ready", value("state"));
        assertEquals(0L, value("pearls_today"));
        assertTrue(lines.isEmpty());
        assertFalse(events.containsKey("ready"));
    }

    @Test
    void profileAndFeatureSwitchesDiscardPendingPickups() {
        clear();
        profile(2);
        assertNull(value("state"));
        assertEquals(0L, value("pearls_today"));
        area("Stronghold");
        area(BELLY);
        read(64);
        read();
        profile(1);
        advance(2);
        read();
        assertEquals("cleared", value("state"));
        assertEquals(1L, value("pearls_today"));
        assertNull(value("piles"));
        assertTrue(shapes().isEmpty());
        area("Stronghold");
        area(BELLY);
        read(64);
        assertFalse(shapes().isEmpty());
        settings.set(Setting.toggle("combat.matriarch.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(shapes().isEmpty());
        assertTrue(values.published().stream().noneMatch(id -> id.value().startsWith(PREFIX)));
    }

    @Test
    void pearlsAreKnownBySkinWithoutAnItem() {
        area(BELLY);
        String skin = HeadSkins.HEAVY_PEARL.iterator().next();
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(1, SeenEntity.HEAD, "texture:" + skin, 0, 64, 0, 1, 2, null, 1L),
                new SeenEntity(2, SeenEntity.HEAD, "texture:" + skin, 0, 65, 0, 1, 2, null, 1L))));
        assertEquals(1L, value("piles"));
    }
}
