package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.Bloodfiend.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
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

class BloodfiendTest {
    private static final SeenEntity HEAD = new SeenEntity(8, SeenEntity.HEAD, "texture:test", 6, 64, 0, .5, 1.975, 3L);
    private static final SeenEntity RIDE = new SeenEntity(7, SeenEntity.RIDE, "minecraft:armor_stand",
            3, 63, 0, .5, 2, "rider:1", 60L);
    private static final SeenEntity GREEN = new SeenEntity(9, SeenEntity.BLOCK, BloodfiendRead.GREEN, 0, 63, 0, 0, 0);
    private static final String NORMAL = "1,200/1,800❤";
    private long now;
    private ReplayHarness game;
    private Values values;
    private final Map<String, List<Map<String, Object>>> events = new HashMap<>();

    @BeforeEach
    void setup(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        game.kernel().settings().set(Bloodfiend.OUTLINE, true);
        for (String event : List.of("twinclaws", "mania", "mania_end", "left_ring", "steak", "effect")) {
            events.put(event, new ArrayList<>());
            game.services().triggers().listen(Id.of("slayer.vampire_" + event), events.get(event)::add);
        }
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("rift");
        quest("Riftstalker Bloodfiend III");
    }

    @AfterEach
    void clean() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void quest(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Slayer Quest"), GameText.of(name))));
    }

    private SeenEntity tag(String name) {
        return new SeenEntity(4, SeenEntity.NAME_TAG, name, 3, 66, 0, .5, 2);
    }

    private void read(String owner, String hp, SeenEntity... extras) {
        var entities = new ArrayList<>(List.of(extras));
        entities.add(new SeenEntity(1, SeenEntity.MOB, null, 3, 64, 0, .6, 2.9));
        entities.add(new SeenEntity(2, SeenEntity.NAME_TAG, "Bloodfiend III " + hp, 3, 67.4, 0, .5, 2));
        entities.add(new SeenEntity(3, SeenEntity.NAME_TAG, "Spawned by: " + owner, 3, 66.8, 0, .5, 2));
        game.accept(new Facts.Entities("Me", 0, 64, 0, entities));
    }

    @Test
    void twinclaws() {
        var claws = tag("TWINCLAWS 1.2s");
        read("Me", NORMAL, claws);
        assertTrue(game.alerts().containsAll(List.of("title Twinclaws", "sound WARNING")));
        assertEquals(1.2, events.get("twinclaws").getFirst().get("seconds"));
        assertEquals(1.2, values.get(TWINCLAWS_SECONDS).orElseThrow());
        now = 400;
        game.ticks(2);
        assertEquals(.8, values.get(TWINCLAWS_SECONDS).orElseThrow());
        now = 4000;
        game.ticks(32);
        read("Me", NORMAL, claws);
        assertEquals(1, events.get("twinclaws").size());
        assertEquals(1, Collections.frequency(game.alerts(), "title Twinclaws"));
    }

    @Test
    void ice() {
        game.services().setInventory(p -> p.test(DaggerAdviceTest.item("HOLY_ICE")));
        read("Me", NORMAL, tag("TWINCLAWS"));
        assertTrue(game.alerts().contains("title Twinclaws · use Holy Ice"));
        assertEquals(Map.of("ice", true, "seconds", -1.0), events.get("twinclaws").getFirst());
        assertTrue(values.get(TWINCLAWS_SECONDS).isEmpty());
    }

    private boolean watching() {
        return game.session().mobs().watchedBlocks().contains(BloodfiendRead.GREEN);
    }

    @Test
    void mania() {
        assertFalse(watching());
        read("Me", NORMAL, RIDE);
        assertEquals("mania", values.get(PHASE).orElseThrow());
        assertEquals(23, values.get(MANIA_SECONDS).orElseThrow());
        assertTrue(watching());
        now = 400;
        game.ticks(2);
        assertEquals(22.6, values.get(MANIA_SECONDS).orElseThrow());
        read("Me", NORMAL, tag("MANIA"), GREEN);
        assertEquals("mania", values.get(PHASE).orElseThrow());
        assertTrue(values.get(MANIA_SECONDS).isEmpty());
        assertTrue(values.get(MANIA_SAFE).orElseThrow());
        now = 1000;
        read("Me", NORMAL, tag("MANIA"));
        assertFalse(values.get(MANIA_SAFE).orElseThrow());
        assertEquals(1, events.get("left_ring").size());
        assertEquals("Back on the green", values.get(Id.of("sbu.alert.line")).orElseThrow());
        read("Me", NORMAL);
        assertTrue(watching());
        read("Me", NORMAL);
        assertFalse(watching());
        assertEquals(1, events.get("mania_end").size());
        assertEquals(1, events.get("mania").size());
    }

    @Test
    void steak() {
        read("Me", "400/1,800❤");
        assertEquals(40, values.get(STEAK_HP).orElseThrow());
        String ready = "350/1,800❤ ҉";
        read("Me", ready);
        read("Me", ready);
        assertTrue(values.get(STEAK).orElseThrow());
        assertEquals(1, Collections.frequency(game.alerts(), "title Use the steak!"));
        assertEquals(List.of(Map.of("health", 350L, "max", 1800L)), events.get("steak"));
        assertTrue(game.services().worldShapes().shapes().stream().anyMatch(s ->
                s instanceof Shape.Outline o && o.argb() == 0xFF55FF55 && !o.throughWalls()));
        SafeMarks.check(game, 0x55FF55, Tone.SUCCESS, "Steak");
        game.ticks(22);
        read("Me", NORMAL);
        read("Me", ready);
        assertEquals(2, Collections.frequency(game.alerts(), "title Use the steak!"));
    }

    private void label(String text) {
        var shapes = game.services().worldShapes().shapes();
        assertTrue(shapes.stream().anyMatch(s -> s instanceof Shape.Label l && text.equals(l.text())));
        for (var shape : shapes) {
            if (shape instanceof Shape.Label l) assertFalse(l.throughWalls());
            if (shape instanceof Shape.Outline o) assertFalse(o.throughWalls());
        }
    }

    @Test
    void effects() {
        read("Me", NORMAL, HEAD);
        read("Me", NORMAL, HEAD);
        label("Spring?");
        assertEquals(1L, values.get(SPRINGS).orElseThrow());
        assertEquals(6.0, values.get(EFFECT_DISTANCE).orElseThrow());
        assertEquals(1, Collections.frequency(game.alerts(), "sound PING"));
        assertEquals(List.of(Map.of("kind", "spring", "count", 1L, "guessed", true)), events.get("effect"));
        assertEquals("test", values.get(LAST_HEAD_TEXTURE).orElseThrow());
        game.kernel().settings().set(SPRING_TEXTURES, "test");
        read("Me", NORMAL, HEAD);
        label("Spring");
        game.kernel().settings().set(SPRING_TEXTURES, "");
        game.kernel().settings().set(ICHOR_TEXTURES, "test");
        read("Me", NORMAL, HEAD);
        label("Ichor");
        assertEquals(1L, values.get(ICHORS).orElseThrow());
    }

    private static SeenEntity skin(String hash) {
        return new SeenEntity(9, SeenEntity.HEAD, "texture:" + hash, 6, 64, 0, .5, 1.975, 3L);
    }

    @Test
    void knownSkinsNeedNoGuess() {
        quest("Riftstalker Bloodfiend V");
        read("Me", NORMAL, skin(HeadSkins.ICHOR));
        label("Ichor");
        assertEquals(1L, values.get(ICHORS).orElseThrow());
        assertEquals(List.of(Map.of("kind", "ichor", "count", 1L, "guessed", false)), events.get("effect"));
        read("Me", NORMAL, skin(HeadSkins.SPRING));
        label("Spring");
        assertEquals(1L, values.get(SPRINGS).orElseThrow());
        // A known skin was seen, so a strange head beside the boss is no effect any more.
        read("Me", NORMAL, HEAD);
        assertEquals(0L, values.get(SPRINGS).orElseThrow());
        assertEquals(0L, values.get(EFFECTS_GUESSED).orElse(0L));
        assertTrue(values.get(LAST_HEAD_TEXTURE).isEmpty());
    }

    @Test
    void guessesDependOnTier() {
        quest("Riftstalker Bloodfiend II");
        read("Me", NORMAL, HEAD);
        assertEquals(0L, values.get(SPRINGS).orElseThrow());
        quest("Riftstalker Bloodfiend V");
        read("Me", NORMAL, HEAD);
        assertEquals(1L, values.get(EFFECTS_GUESSED).orElseThrow());
        assertEquals(0L, values.get(SPRINGS).orElseThrow());
        label("Spring?");
    }

    @Test
    void card() {
        read("Me", "400/1,800❤", RIDE);
        assertEquals(400L, values.get(BossHighlight.HEALTH).orElseThrow());
        values.publish(io.github.maltenn.skyblockultimate.api.hud.HudWidget.EXPANDED).set(true);
        String card = SlayerTracker.content(values).toString();
        for (String word : List.of("Mania", "Steak", "Boss health", "400")) assertTrue(card.contains(word), card);
    }

    private void cleared() {
        for (var key : List.of(PHASE, TIER, HEALTH, MAX_HEALTH, STEAK, STEAK_HP, TWINCLAWS_SECONDS,
                MANIA_SECONDS, MANIA_SAFE, SPRINGS, ICHORS, EFFECTS_GUESSED, EFFECT_DISTANCE)) {
            assertTrue(values.get(key).isEmpty(), key.toString());
        }
        assertFalse(watching());
    }

    @Test
    void gates() {
        read("Other", NORMAL, RIDE);
        cleared();
        quest("Voidgloom Seraph IV");
        read("Me", NORMAL, RIDE);
        cleared();
        location("hub");
        quest("Riftstalker Bloodfiend III");
        read("Me", NORMAL, RIDE);
        cleared();
    }

    @Test
    void deathAndProfile() {
        read("Me", NORMAL, HEAD, RIDE);
        assertTrue(watching());
        game.kernel().events().post(new MobDied(1, "Bloodfiend", OptionalLong.of(1800), List.of(), false));
        cleared();
        assertTrue(values.get(LAST_HEAD_TEXTURE).isPresent());
        read("Me", NORMAL, HEAD, RIDE);
        game.accept(new Facts.Chat(GameText.of("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16"), false));
        cleared();
        assertTrue(values.get(LAST_HEAD_TEXTURE).isEmpty());
    }

    @Test
    void grace() {
        read("Me", NORMAL, RIDE);
        read("Other", NORMAL);
        assertTrue(values.get(PHASE).isPresent());
        now = 2100;
        game.ticks(2);
        cleared();
    }

    @Test
    void secondMessageWhenItIsTimeForIce() {
        game.kernel().settings().set(Bloodfiend.TWINCLAWS_CUE, 1.0);
        read("Me", NORMAL, tag("TWINCLAWS 1.8s"));
        assertFalse(game.alerts().contains("title Twinclaws now"));
        now = 900;
        game.ticks(2);
        assertTrue(game.alerts().contains("title Twinclaws now"));
        now = 1200;
        game.ticks(2);
        assertEquals(1, Collections.frequency(game.alerts(), "title Twinclaws now"));
    }
}
