package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.Cocoons.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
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

class CocoonsTest {
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private static final String CAUGHT = CocoonPatterns.CAUGHT.examples().getFirst();
    private static final SeenEntity TAG = new SeenEntity(1, SeenEntity.NAME_TAG,
            "[Lv30] Crypt Ghoul 2,000\u2764", 1, 67, 0, 1, 2);
    private static final SeenEntity BODY = new SeenEntity(2, SeenEntity.MOB, "Zombie", 1, 64, 0, 1, 2);
    private static final SeenEntity HEAD = new SeenEntity(3, SeenEntity.HEAD, "texture:abc", 1, 64, 0, 1, 2, 10L);

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().services().get(Settings.class);
        settings.set(OWN_TITLE, true);
        settings.set(OWN_SOUND, true);
        settings.set(SLAYER_TITLE, true);
        settings.set(SLAYER_SOUND, true);
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertFalse(game.alerts().stream().anyMatch(line -> line.startsWith("chat ")), game.alerts().toString());
    }

    private List<Map<String, Object>> listen(String key) {
        List<Map<String, Object>> events = new ArrayList<>();
        game.services().triggers().listen(Id.of("cocoon." + key), events::add);
        return events;
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false, List.of()));
    }

    private void read(SeenEntity... entities) {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(entities)));
    }

    private void label(String text) {
        assertTrue(game.services().worldShapes().shapes().stream().anyMatch(s ->
                s instanceof Shape.Label l && !l.throughWalls() && l.text().equals(text)),
                game.services().worldShapes().shapes().toString());
    }

    @Test
    void catchAndLastRow() {
        var caught = listen("caught");
        assertEquals(Element.EMPTY, content(values));
        settings.set(WARN_NAMES, "spider, GHOUL");
        chat(CAUGHT);
        assertTrue(game.alerts().contains("title Cocooned Crypt Ghoul"));
        assertTrue(game.alerts().contains("sound MOB"));
        assertEquals("Crypt Ghoul", values.get(LAST_NAME).orElseThrow());
        assertEquals("Crypt Ghoul", caught.getFirst().get("name"));
        assertEquals(1L, values.get(SESSION).orElseThrow());
        assertNotEquals(Element.EMPTY, content(values));
        now = now.plusSeconds(20);
        game.ticks(20);
        assertEquals(Element.EMPTY, content(values));
    }

    @Test
    void filteredCatchStillCounts() {
        settings.set(WARN_NAMES, "enderman");
        chat(CAUGHT);
        assertTrue(game.alerts().isEmpty());
        assertEquals(1L, values.get(SESSION).orElseThrow());
    }

    @Test
    void holdsWarpsForARareMobOnly() {
        chat(CAUGHT);
        assertTrue(values.get(RARE).isEmpty());
        chat("CAUGHT! You cocooned a Yeti!");
        assertEquals("Yeti", values.get(RARE).orElseThrow());
        chat(CAUGHT);
        assertEquals("Yeti", values.get(RARE).orElseThrow(), "another catch does not free it");
        now = now.plusSeconds(8);
        game.ticks(20);
        assertTrue(values.get(RARE).isEmpty());
        chat("CAUGHT! You cocooned an Exalted Minos Inquisitor!");
        assertEquals("Exalted Minos Inquisitor", values.get(RARE).orElseThrow());
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "garden", null));
        assertTrue(values.get(RARE).isEmpty(), "left behind");
        chat(CocoonPatterns.SLAYER.examples().getFirst());
        assertEquals("Slayer boss", values.get(RARE).orElseThrow());
        settings.set(WARP_GUARD, false);
        assertTrue(values.get(RARE).isEmpty());
        chat("CAUGHT! You cocooned a Yeti!");
        assertTrue(values.get(RARE).isEmpty());
    }

    @Test
    void aHatchedMobHoldsNothing() {
        var yeti = new SeenEntity(1, SeenEntity.NAME_TAG, "[Lv175] Yeti 2,000\u2764", 1, 67, 0, 1, 2);
        chat("CAUGHT! You cocooned a Yeti!");
        read(yeti, BODY, HEAD);
        assertTrue(values.get(RARE).isPresent());
        now = now.plusSeconds(3);
        read(yeti, BODY);
        assertTrue(values.get(RARE).isEmpty());
    }

    @Test
    void slayerGrace() {
        var events = listen("slayer");
        chat(CocoonPatterns.SLAYER.examples().getFirst());
        assertTrue(game.alerts().contains("title Slayer boss cocooned"));
        assertEquals(1, events.size());
        now = now.plusSeconds(5);
        game.ticks(100);
        assertTrue(values.get(SLAYER).orElseThrow());
        now = now.plusSeconds(1);
        game.ticks(20);
        assertFalse(values.get(SLAYER).orElseThrow());
    }

    @Test
    void lateHatchAndRiftReset() {
        read(TAG, BODY);
        chat("CAUGHT! You cocooned an Enderman!");
        read(HEAD);
        assertEquals(1L, values.get(COUNT).orElseThrow());
        assertEquals("abc", values.get(TEXTURE).orElseThrow());
        label("Enderman · 6.4s");
        now = now.plusSeconds(7);
        game.ticks(20);
        label("Enderman · hatching");
        SafeMarks.check(game, 0xFF5555, Tone.DANGER);
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "rift", null));
        chat(CAUGHT);
        read(TAG, BODY, HEAD);
        assertFalse(game.alerts().contains("title Cocooned Crypt Ghoul"));
        assertEquals(0L, values.get(COUNT).orElseThrow());
        assertTrue(values.get(TEXTURE).isEmpty());
        assertEquals(Element.EMPTY, content(values));
    }

    @Test
    void measuredAfterThreeHatches() {
        var events = listen("hatched");
        for (int i = 0; i < 3; i++) {
            chat(CAUGHT);
            read(TAG, BODY, HEAD);
            now = now.plusSeconds(5);
            read(TAG, BODY);
            assertEquals(i + 1, events.size());
            assertEquals(5.0, events.getLast().get("seconds"));
            assertEquals(0L, values.get(COUNT).orElseThrow());
        }
        assertEquals(5.0, values.get(HATCH_SECONDS).orElseThrow());
    }

    @Test
    void configuredOnly() {
        settings.set(GUESS, false);
        read(TAG, BODY, HEAD);
        assertEquals(0L, values.get(COUNT).orElseThrow());
        settings.set(COCOON_TEXTURES, "foo, abc");
        settings.set(DEFAULT_HATCH, 70L);
        read(TAG, BODY, HEAD);
        label("Crypt Ghoul · 7.0s");
        assertTrue(values.get(TEXTURE).isEmpty());
    }

    @Test
    void onlyWhatTheQuestNeeds() {
        assertTrue(Cocoons.wanted("Crypt Ghoul", null));
        assertTrue(Cocoons.wanted("Mob", "Revenant Horror IV"));
        assertFalse(Cocoons.wanted("Crypt Ghoul", "Revenant Horror IV"));
        assertTrue(Cocoons.wanted("Revenant Champion", "Revenant Horror IV"));
        assertFalse(Cocoons.wanted("Tarantula Beast", "Revenant Horror IV"));
        assertTrue(Cocoons.wanted("Revenant Horror", "Revenant Horror IV"));
    }

    /** The player walks up to somebody's cocoon that has been there for four seconds. */
    @Test
    void aCocoonFoundHalfwayDoesNotTeachAShortTime() {
        settings.set(COCOON_TEXTURES, "abc");
        settings.set(DEFAULT_HATCH, 70L);
        for (int i = 0; i < 3; i++) {
            read(TAG, BODY, new SeenEntity(10 + i, SeenEntity.HEAD, "texture:abc", 1, 64, 0, 1, 2, 80L));
            label("Crypt Ghoul · 3.0s");
            now = now.plusSeconds(3);
            read(TAG, BODY);
        }
        assertEquals(7.0, values.get(HATCH_SECONDS).orElseThrow());
    }
}
