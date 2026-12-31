package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SpecialMobsTest {
    private static final String RUNIC = "[Lv90] Zombie 8,000/8,000❤";
    private static final String CORRUPTED = "[Lv90] aCorrupted Zombiea 6,000/6,000❤";
    private static final String DROP = "VERY RARE DROP!  (◆ End Rune I)";
    private static final String PROFILE = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b1";
    private final List<Map<String, Object>> spots = new ArrayList<>();
    private final List<Map<String, Object>> kills = new ArrayList<>();
    private final List<Map<String, Object>> drops = new ArrayList<>();
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private Tracker tracker;

    @BeforeEach
    void start(@TempDir Path folder) {
        var combat = new GeneratedModule().modules().getFirst();
        var features = combat.features().stream().filter(f -> f.id().equals(Id.of("combat.special_mobs"))).toList();
        game = ReplayHarness.withServices(folder, () -> now,
                new ModuleDescriptor(combat.id(), combat.dependsOn(), features));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        settings.set(SpecialMobs.ALERT_RUNIC, true); // off by default since the 2026-12-21 playtest
        tracker = game.services().trackers().tracker(SpecialMobs.TRACKER);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("hub");
        game.services().triggers().listen(Id.of("combat.special_spotted"), spots::add);
        game.services().triggers().listen(Id.of("combat.special_killed"), kills::add);
        game.services().triggers().listen(Id.of("combat.rune_drop"), drops::add);
    }

    @AfterEach
    void noErrors() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void read(String line, boolean purple, int... positions) {
        var entities = new ArrayList<SeenEntity>();
        for (int x : positions) {
            entities.add(new SeenEntity(x, SeenEntity.MOB, null, x, 64, 0, 0.6, 2));
            entities.add(new SeenEntity(100 + x, SeenEntity.NAME_TAG, line, x, 66, 0, 0, 0,
                    purple ? "color:aa00aa" : "color:ffffff", 4L));
        }
        game.accept(new Facts.Entities("Me", 0, 64, 0, entities));
    }

    private void death(int id, String line, boolean own) {
        Deaths.post(game, new MobDied(id, "Zombie", OptionalLong.empty(), List.of(line), own));
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    @Test
    void runicOnceAndCard() {
        read(RUNIC, true, 12);
        read(RUNIC, true, 12);
        assertEquals(1, shapes().size());
        var box = (Shape.Outline) shapes().getFirst();
        assertEquals(0xFFFF55FF, box.argb());
        assertFalse(box.throughWalls());
        assertFalse(box.filled());
        assertEquals(List.of("title Runic Zombie", "sound MOB"), game.alerts());
        assertEquals(1, spots.size());
        assertEquals("runic", spots.getFirst().get("kind"));
        assertEquals(1L, values.get(SpecialMobs.RUNIC_NEAR).orElseThrow());
        assertEquals(Ui.card(Ui.row("Runic near", "1"), Ui.row("Corrupted near", "0"),
                Ui.row("Nearest", "Runic Zombie · 12 m"), Ui.row("Kills", "0 runic · 0 corrupted"),
                Ui.row("Runes dropped", "0")), SpecialMobs.content(values));
    }

    @Test
    void ownKillsAndRuneTiming() {
        read(RUNIC, true, 1, 4);
        death(1, RUNIC, false);
        death(4, RUNIC, true);
        assertEquals(List.of(Map.of("kind", "runic", "name", "Zombie", "level", 90)), kills);
        assertEquals(1L, values.get(SpecialMobs.RUNIC_KILLS).orElseThrow());
        chat(DROP);
        assertEquals(1L, values.get(SpecialMobs.RUNES_DROPPED).orElseThrow());
        assertEquals(Map.of("after_runic", true, "count", 1L, "rune", "End", "tier", "I"), drops.getFirst());
        now = now.plusSeconds(6);
        chat("VERY RARE DROP!  (2x Pestilence Rune I)");
        assertEquals(false, drops.getLast().get("after_runic"));
        assertEquals(3L, values.get(SpecialMobs.RUNES_DROPPED).orElseThrow());
        now = now.plusSeconds(5);
        death(1, RUNIC, true);
        assertEquals(1, kills.size());
        death(8, CORRUPTED, true);
        death(8, CORRUPTED, true);
        assertEquals(1L, values.get(SpecialMobs.CORRUPTED_KILLS).orElseThrow());
    }

    @Test
    void letterGlyphHasOneBodyAndOptionalAlert() {
        read(CORRUPTED, false, 2);
        assertEquals("aCorrupted Zombiea", game.session().mobs().nearby().getFirst().name());
        assertEquals(0xFFAA00AA, ((Shape.Outline) shapes().getFirst()).argb());
        assertEquals(1, spots.size());
        assertEquals("corrupted", spots.getFirst().get("kind"));
        assertTrue(game.alerts().isEmpty());
        settings.set(SpecialMobs.ALERT_CORRUPTED, true);
        read(CORRUPTED, false, 2, 5);
        assertEquals(List.of("title Corrupted Zombie", "sound PING"), game.alerts());
        assertEquals(2, spots.size());
    }

    @Test
    void diamondGlyphHasNoMobEvenWithBody() {
        settings.set(SpecialMobs.MARK, "name");
        read("[Lv90] ◆Corrupted Zombie◆ 6,000/6,000❤", true, 2);
        assertTrue(game.session().mobs().nearby().isEmpty());
        assertEquals(1L, values.get(SpecialMobs.CORRUPTED_NEAR).orElseThrow());
        assertEquals("Zombie", spots.getFirst().get("name"));
        assertTrue(shapes().isEmpty());
    }

    @Test
    void bothWithLabelAndInvalidColor() {
        settings.set(SpecialMobs.MARK, "name");
        settings.set(SpecialMobs.BOTH_COLOR, "bad");
        read(CORRUPTED, true, 2);
        assertEquals(0xFFFF5555, ((Shape.Outline) shapes().getFirst()).argb());
        var label = (Shape.Label) shapes().getLast();
        assertEquals("Runic · Corrupted", label.text());
        assertFalse(label.throughWalls());
        assertEquals("Runic Corrupted Zombie", values.get(SpecialMobs.SPECIAL_NEAREST).orElseThrow());
        assertEquals(1, tracker.session("runic_seen"));
        assertEquals(1, tracker.session("corrupted_seen"));
        death(2, CORRUPTED, true);
        assertEquals(1, tracker.session("runic_kills"));
        assertEquals(1, tracker.session("corrupted_kills"));
    }

    @Test
    void nearestThirtyAndThrottle() {
        read(RUNIC, true, 33);
        assertTrue(spots.isEmpty());
        assertEquals(0L, values.get(SpecialMobs.RUNIC_NEAR).orElseThrow());
        assertTrue(values.get(SpecialMobs.SPECIAL_DISTANCE).isEmpty());
        read(RUNIC, true, java.util.stream.IntStream.iterate(32, i -> i > 0, i -> i - 1).toArray());
        assertEquals(30, shapes().size());
        assertEquals(1.0, ((Shape.Outline) shapes().getFirst()).box().center().x());
        assertEquals(32, spots.size());
        assertEquals(2, game.alerts().size());
        now = now.plusSeconds(11);
        game.ticks(220);
        settings.set(SpecialMobs.BOX, false);
        read(RUNIC, true, 3);
        assertTrue(shapes().isEmpty());
        assertEquals(4, game.alerts().size());
    }

    @Test
    void classifiedMobsNeverFeedNormalHealth() {
        read(RUNIC, true, 1);
        game.session().mobs().tagColorsAvailable(false);
        read("[Lv90] Zombie 32k/32k❤", false, 2);
        assertEquals(1, spots.size());
        read("[Lv90] Zombie 2k/2k❤", false, 3);
        read(RUNIC, false, 4);
        assertEquals("health", spots.getLast().get("source"));
        assertEquals(true, spots.getLast().get("confirmed"));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 m2A"))));
        read(RUNIC, false, 5);
        assertEquals(2, spots.size());
    }

    @Test
    void quietAndProfileResets() {
        chat(PROFILE + "6");
        read(RUNIC, true, 1);
        chat(PROFILE + "7");
        assertTrue(values.get(SpecialMobs.RUNIC_NEAR).isEmpty());
        assertTrue(shapes().isEmpty());
        assertEquals(0, tracker.total("runic_seen"));
        chat(PROFILE + "6");
        assertEquals(1, tracker.total("runic_seen"));
        for (String island : List.of("rift", "dungeon")) {
            location(island);
            read(RUNIC, true, 2);
            chat(DROP);
            death(2, CORRUPTED, true);
            assertTrue(values.get(SpecialMobs.RUNIC_NEAR).isEmpty());
            assertTrue(values.get(SpecialMobs.CORRUPTED_NEAR).isEmpty());
            assertTrue(shapes().isEmpty());
        }
        assertTrue(kills.isEmpty());
        assertTrue(drops.isEmpty());
        assertEquals(1, spots.size());
        assertEquals(2, game.alerts().size());
    }

    private void wear() {
        game.session().values().publish(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.ARMOR_HELMET).set(
                io.github.maltenn.skyblockultimate.domain.item.ItemReader.read(Map.of("id",
                        io.github.maltenn.skyblockultimate.api.skyblock.HelmetDrops.HELMET), "Hat", List.of(), 1).orElseThrow());
    }

    @Test
    void theArchfiendHelmetDoublesOrDeletesARune() {
        wear();
        chat(DROP);
        assertTrue(drops.isEmpty(), "waits for the helmet");
        chat("WOMP WOMP! You just DELETED a ◆ End Rune I!");
        game.ticks(10);
        assertTrue(drops.isEmpty());
        assertEquals(0L, values.get(SpecialMobs.RUNES_DROPPED).orElseThrow());
        chat("VERY RARE DROP!  (2x Pestilence Rune I)");
        chat("JACKPOT! You just DOUBLED a ◆ Pestilence Rune I x2!");
        assertEquals(4L, drops.getFirst().get("count"));
        assertEquals(4L, values.get(SpecialMobs.RUNES_DROPPED).orElseThrow());
        chat(DROP);
        game.ticks(10);
        assertEquals(5L, values.get(SpecialMobs.RUNES_DROPPED).orElseThrow());
    }
}
