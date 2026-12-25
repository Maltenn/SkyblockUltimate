package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.BlockChanged;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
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

class VoidGlyphsTest {
    private long now;
    private ReplayHarness game;
    private Values values;
    private final List<String> events = new ArrayList<>();
    private final List<Map<String, Object>> fields = new ArrayList<>();
    private static final SeenEntity FAR = beacon(SeenEntity.BLOCK, 0, 7);
    private static final SeenEntity NEAR = beacon(SeenEntity.BLOCK, 0, 2);

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        for (String suffix : List.of("glyph", "glyph_cleared", "glyph_missed", "skulls", "skulls_clear")) {
            game.services().triggers().listen(Id.of("slayer.void_" + suffix), data -> {
                events.add(data.getOrDefault("state", suffix).toString());
                fields.add(data);
            });
        }
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("combat_3");
    }

    @AfterEach
    void clean() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private static SeenEntity beacon(String kind, int id, int x) {
        return new SeenEntity(id, kind, GlyphTracker.BEACON, x, 64, 0, 0, 0);
    }

    private void read(String owner, SeenEntity... blocks) {
        var entities = new ArrayList<>(List.of(blocks));
        if (owner != null) {
            entities.add(new SeenEntity(1, SeenEntity.MOB, null, 3, 64, 0, .6, 2.9));
            entities.add(new SeenEntity(2, SeenEntity.NAME_TAG, "☠ Voidgloom Seraph 15M❤", 3, 67.4, 0, .5, 1.975));
            entities.add(new SeenEntity(3, SeenEntity.NAME_TAG, "Spawned by: " + owner, 3, 66.8, 0, .5, 1.975));
        }
        game.accept(new Facts.Entities("Me", 0, 64, 0, entities));
    }

    private void tick(long millis) {
        now = millis;
        game.ticks(2);
    }

    private long alerts(String text) {
        return game.alerts().stream().filter(text::equals).count();
    }

    @Test
    void ownFightOnlyAndWatchStartsBeforeBaseline() {
        read("Other", beacon(SeenEntity.CARRIED_BLOCK, 1, 3), NEAR);
        assertFalse(game.session().mobs().watchedBlocks().contains(GlyphTracker.BEACON));
        assertTrue(events.isEmpty());
        read("Me");
        assertTrue(game.session().mobs().watchedBlocks().contains(GlyphTracker.BEACON));
        read("Me", NEAR);
        assertTrue(values.get(VoidGlyphs.STATE).isEmpty());
        read("Me", NEAR, FAR);
        assertEquals(1L, values.get(VoidGlyphs.COUNT).orElseThrow());
        read(null);
        assertFalse(game.session().mobs().watchedBlocks().contains(GlyphTracker.BEACON));
        tick(2100);
        assertTrue(values.get(VoidGlyphs.STATE).isEmpty());
        assertTrue(values.get(VoidGlyphs.SKULLS).isEmpty());
    }

    @Test
    void cycleAndSession() {
        read("Me");
        var hand = beacon(SeenEntity.CARRIED_BLOCK, 1, 3);
        read("Me", hand);
        read("Me", hand);
        assertEquals("carried", values.get(VoidGlyphs.STATE).orElseThrow());
        assertEquals(1, alerts("title Glyph in hand"));
        read("Me", beacon(SeenEntity.WORN_BLOCK, 9, 4));
        assertEquals("thrown", values.get(VoidGlyphs.STATE).orElseThrow());
        read("Me", NEAR);
        read("Me", NEAR);
        assertEquals("placed", values.get(VoidGlyphs.STATE).orElseThrow());
        assertEquals(2.6, values.get(VoidGlyphs.DISTANCE).orElseThrow());
        assertTrue(values.get(VoidGlyphs.IN_REACH).orElseThrow());
        assertEquals(1, alerts("title Break the glyph"));
        assertEquals(1, alerts("sound WARNING"));
        tick(3400);
        assertEquals(1.6, values.get(VoidGlyphs.SECONDS).orElseThrow());
        assertEquals(1, alerts("sound PING"));
        String card = SlayerTracker.content(values).toString();
        assertTrue(card.contains("Glyph") && card.contains("1.6s left · 2.6 m · in reach"));
        assertTrue(card.contains(Tone.DANGER.color().toString()));
        game.kernel().events().post(new BlockBroken(GlyphTracker.BEACON, new Vec3(2, 64, 0), now));
        read("Me");
        assertEquals(1L, values.get(VoidGlyphs.CLEARED).orElseThrow());
        assertEquals(1.6, fields.getLast().get("seconds_left"));
        read("Me", FAR);
        tick(8300);
        read("Me");
        assertEquals(List.of("carried", "thrown", "placed", "glyph_cleared", "placed", "glyph_missed"), events);
        assertEquals(4.9, values.get(VoidGlyphs.LIFETIME).orElseThrow());
        assertTrue(values.get(VoidGlyphs.LEARNED).orElseThrow());
        location("hub");
        assertFalse(game.session().mobs().watchedBlocks().contains(GlyphTracker.BEACON));
        location("combat_3");
        read("Me");
        assertEquals(1L, values.get(VoidGlyphs.MISSED).orElseThrow());
        assertEquals(4.9, values.get(VoidGlyphs.LIFETIME).orElseThrow());
        game.accept(new Facts.Chat(GameText.of("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16"), false));
        read("Me");
        assertEquals(0L, values.get(VoidGlyphs.MISSED).orElseThrow());
        assertEquals(0L, values.get(VoidGlyphs.CLEARED).orElseThrow());
        assertFalse(values.get(VoidGlyphs.LEARNED).orElseThrow());
    }

    @Test
    void markersFollowTheFlightAndVanishOnWorldChange() {
        read("Me", beacon(SeenEntity.CARRIED_BLOCK, 1, 3));
        assertTrue(label("Glyph in hand"));
        read("Me", beacon(SeenEntity.WORN_BLOCK, 9, 4));
        read("Me", beacon(SeenEntity.WORN_BLOCK, 9, 5));
        assertTrue(label("Glyph"));
        assertTrue(game.services().worldShapes().shapes().stream().anyMatch(s ->
                s instanceof Shape.Line line && !line.throughWalls() && line.from().equals(new Vec3(4, 64, 0))));
        read("Me", FAR, NEAR);
        tick(1600);
        assertTrue(label("Glyph 3.4s"));
        assertTrue(SlayerTracker.content(values).toString().contains("2× 3.4s"));
        assertTrue(game.services().worldShapes().shapes().stream().anyMatch(s ->
                s instanceof Shape.Outline box && !box.throughWalls() && box.filled()));
        assertTrue(game.services().worldShapes().shapes().stream().anyMatch(Shape.Beam.class::isInstance));
        game.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "combat_3", null));
        assertFalse(game.session().mobs().watchedBlocks().contains(GlyphTracker.BEACON));
        assertTrue(values.get(VoidGlyphs.STATE).isEmpty());
        assertFalse(label("Glyph 3.4s"));
    }

    private boolean label(String text) {
        return game.services().worldShapes().shapes().stream().anyMatch(s ->
                s instanceof Shape.Label label && !label.throughWalls() && label.text().equals(text));
    }

    @Test
    void urgentOnlyOutsideReachInFinalTwoSeconds() {
        read("Me");
        read("Me");
        read("Me", FAR);
        tick(3000);
        assertEquals(0, alerts("sound PING"));
        tick(3100);
        tick(4000);
        assertEquals(1, alerts("sound PING"));
        tick(4100);
        tick(6000);
        assertEquals(2, alerts("sound PING"));
    }

    @Test
    void skullsWorkEvenWithoutPlacedBlocks() {
        game.session().mobs().blocksAvailable(false);
        var skull = new SeenEntity(8, SeenEntity.HEAD, "texture:test", 4, 64, 0, .5, 1.975, 3L);
        read("Me", skull);
        read("Me", skull);
        assertEquals(1L, values.get(VoidGlyphs.SKULLS).orElseThrow());
        String card = SlayerTracker.content(values).toString();
        assertTrue(card.contains("Skulls") && card.contains("1 · 4.0 m"));
        assertTrue(card.contains("Glyph marker unavailable"));
        read("Me");
        read("Me");
        assertEquals(List.of("skulls", "skulls_clear"), events);
    }

    /** The server takes the block the player digs, and the client predicts no break. */
    private void serverMined(String block, Vec3 at, String to, long millis) {
        game.session().minedBlocks().digging(at, millis);
        game.session().minedBlocks().changed(block, to, at, millis);
        game.kernel().events().post(new BlockChanged(block, to, at, millis));
    }

    @Test
    void clearedWhenOnlyTheServerTakesTheGlyph() {
        read("Me");
        read("Me");
        read("Me", NEAR);
        tick(3400);
        serverMined(GlyphTracker.BEACON, new Vec3(2, 64, 0), "minecraft:air", now);
        read("Me");
        assertEquals(1L, values.get(VoidGlyphs.CLEARED).orElseThrow());
        assertTrue(values.get(VoidGlyphs.MISSED).orElse(0L) == 0);
    }
}
