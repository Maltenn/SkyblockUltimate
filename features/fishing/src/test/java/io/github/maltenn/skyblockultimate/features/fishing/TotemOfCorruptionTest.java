package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.features.fishing.TotemOfCorruption.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TotemOfCorruptionTest {
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private final List<Map<String, Object>> placed = new ArrayList<>(), ended = new ArrayList<>(),
            expiring = new ArrayList<>(), outside = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("hub");
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().settings();
        var triggers = game.services().triggers();
        triggers.listen(Id.of("fishing.totem_placed"), placed::add);
        triggers.listen(Id.of("fishing.totem_expiring"), expiring::add);
        triggers.listen(Id.of("fishing.totem_left_range"), outside::add);
        triggers.listen(Id.of("fishing.totem_expired"), ended::add);
        game.ticks(10);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void island(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    private void advance(int seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private SeenEntity tag(int id, String text, int x, double y) {
        return new SeenEntity(id, SeenEntity.NAME_TAG, text, x, y, 0, 1, 2);
    }

    private void read(int x, SeenEntity... tags) {
        game.accept(new Facts.Entities("Me", x, 64, 0, List.of(tags)));
    }

    private void stack(int x, String who, String time) {
        read(x, tag(1, "Totem of Corruption", 0, 64), tag(2, time, 0, 64.5), tag(3, "Owner: " + who, 0, 63.5));
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    @Test
    void countsDownBeyondVisibleTagsAndWarnsOnce() {
        stack(1, "Me", "13s");
        assertEquals(13L, values.get(SECONDS).orElseThrow());
        assertTrue(values.get(OWN).orElseThrow());
        assertTrue(values.get(IN_RANGE).orElseThrow());
        assertEquals(List.of(Map.of("owner", "Me", "seconds", 13L, "own", true)), placed);
        advance(1);
        assertEquals(12L, values.get(SECONDS).orElseThrow());
        read(40);
        assertTrue(shapes().isEmpty());
        assertFalse(values.get(IN_RANGE).orElseThrow());
        advance(1);
        assertTrue(outside.isEmpty());
        advance(1);
        advance(1);
        assertEquals(9L, values.get(SECONDS).orElseThrow());
        assertEquals(List.of(Map.of("distance", 40L)), outside);
        assertEquals(List.of(Map.of("seconds", 10L, "own", true)), expiring);
        for (String alert : List.of("title Totem ends in 10s", "sound WARNING")) {
            assertEquals(1, Collections.frequency(game.alerts(), alert));
        }
        advance(9);
        assertEquals(1, ended.size());
        assertTrue(values.get(COUNT).isEmpty());
        advance(5);
        assertEquals(1, ended.size());
    }

    /** Turning the built-in line off is what a player with an own rule for it does. */
    @Test
    void leavingStillFiresForOwnRulesWithTheLineOff() {
        settings.set(RANGE_WARNING, false);
        List<String> lines = new ArrayList<>();
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        stack(0, "Me", "2m");
        stack(35, "Me", "2m");
        advance(2);
        assertEquals(1, outside.size());
        assertEquals(List.of(), lines);
    }

    @Test
    void exitNeedsReentryAndCooldown() {
        stack(0, "Me", "2m");
        stack(35, "Me", "2m");
        advance(2);
        stack(1, "Me", "1m 58s");
        stack(32, "Me", "1m 58s");
        advance(29);
        assertEquals(1, outside.size());
        advance(1);
        assertEquals(2, outside.size());
        advance(31);
        assertEquals(2, outside.size());
    }

    @Test
    void actualTrackerCatchesOnlyInsideAndExpiresOnShortDisappearance() {
        stack(2, "Me", "30s");
        game.accept(new Facts.Chat(GameText.of("A Squid appeared."), false));
        assertEquals(1L, values.get(CATCHES).orElseThrow());
        stack(33, "Me", "25s");
        game.accept(new Facts.Chat(GameText.of("You caught a Sea Walker."), false));
        assertEquals(2L, values.get(FishingTracker.CAUGHT_SESSION).orElseThrow());
        stack(1, "Me", "2s");
        read(1);
        assertEquals(List.of(Map.of("owner", "Me", "own", true, "catches", 1L)), ended);
        assertTrue(values.get(SECONDS).isEmpty());
        assertEquals(1, placed.size());
    }

    @Test
    void unknownTimeTwoMissesAndTrackerRebase() {
        settings.set(Setting.toggle("fishing.tracker.enabled", true), false);
        game.kernel().features().refresh();
        read(1, tag(1, "Totem of Corruption", 0, 64), tag(3, "Owner: Me", 0, 65));
        assertTrue(values.get(CARD).isPresent());
        assertNull(values.get(CARD).orElseThrow().caught());
        assertTrue(values.get(SECONDS).isEmpty());
        assertTrue(placed.isEmpty());
        stack(1, "Me", "30s");
        assertEquals(1, placed.size());
        try (var source = values.publish(FishingTracker.CAUGHT_SESSION)) {
            source.set(7L);
            source.set(10L);
            source.set(0L);
            source.set(1L);
            assertEquals(4L, values.get(CATCHES).orElseThrow());
        }
        assertTrue(values.get(CATCHES).isEmpty());
        read(2);
        assertTrue(shapes().isEmpty());
        assertTrue(ended.isEmpty());
        read(2);
        assertEquals(1, ended.size());
    }

    @Test
    void onlyTheSelectedVisibleTotemCoversWitchParticles() {
        var limits = game.services().renderLimits();
        stack(1, "Alex", "38s");
        settings.set(OWN_ONLY, false);
        assertTrue(limits.current().local().particles().isEmpty());
        settings.set(HIDE_PARTICLES, true);
        assertEquals(0, limits.current().local().particles().iterator().next().center().x());
        read(1, tag(1, "Totem of Corruption", 0, 64), tag(2, "Owner: Alex", 0, 65),
                tag(4, "Totem of Corruption", 20, 64), tag(5, "Owner: Me", 20, 65), tag(6, "45s", 20, 66));
        var spots = limits.current().local().particles();
        assertEquals(1, spots.size());
        var selected = spots.iterator().next();
        assertEquals(20, selected.center().x());
        assertEquals(2, selected.radius());
        assertEquals(java.util.Set.of("minecraft:witch"), selected.types());
        settings.set(RING, false);
        assertTrue(limits.current().local().particles().isEmpty());
        settings.set(RING, true);
        assertEquals(spots, limits.current().local().particles());
        settings.set(RING_COLOR, "00112233");
        assertTrue(limits.current().local().particles().isEmpty());
        settings.set(RING_COLOR, "");
        assertEquals(spots, limits.current().local().particles());
        advance(46);
        assertTrue(limits.current().local().particles().isEmpty());
    }

    private boolean happening() {
        game.hud().frame(new TextCanvas(200, 100), new HudSpace(1200, 900, 1, 1), Map.of(), null);
        return game.hud().happening(Id.of("fishing.totem"));
    }

    @Test
    void otherPlayersAndOwnFirst() {
        stack(1, "Alex", "38s");
        assertTrue(values.get(COUNT).isEmpty());
        settings.set(OWN_ONLY, false);
        var card = values.get(CARD).orElseThrow();
        assertEquals(Tone.NEUTRAL, card.tone());
        assertEquals("Alex", card.owner());
        assertFalse(happening(), "the label at the totem says it all");
        assertEquals("Alex · 38s", ((Shape.Label) shapes().getLast()).text());
        read(1, tag(1, "Totem of Corruption", 0, 64), tag(2, "Owner: Alex", 0, 65),
                tag(4, "Totem of Corruption", 32, 64), tag(5, "Owner: Me", 32, 65), tag(6, "45s", 32, 66));
        assertEquals(2L, values.get(COUNT).orElseThrow());
        assertEquals("Me", values.get(OWNER).orElseThrow());
        assertEquals(Tone.WARNING, values.get(CARD).orElseThrow().tone());
        assertTrue(happening(), "out of reach");
        settings.set(RANGE, 32L);
        assertTrue(values.get(IN_RANGE).orElseThrow());
        settings.set(HUD, false);
        assertTrue(values.get(CARD).isEmpty());
        assertEquals(45L, values.get(SECONDS).orElseThrow());
    }

    @Test
    void ringAndLabelUseVisibleStackAndFollowSettings() {
        stack(0, "Me", "1m 42s");
        assertEquals(49, shapes().size());
        for (Shape shape : shapes().subList(0, 48)) {
            var line = (Shape.Line) shape;
            assertFalse(line.throughWalls());
            assertEquals(62, line.from().y());
            assertEquals(30, Math.hypot(line.from().x(), line.from().z()), .001);
        }
        var label = (Shape.Label) shapes().getLast();
        assertFalse(label.throughWalls());
        assertFalse(label.showDistance());
        assertEquals("1m 42s", label.text());
        assertEquals(65, label.position().y());
        settings.set(RING_COLOR, "123456");
        assertEquals(0xff123456, ((Shape.Line) shapes().getFirst()).argb());
        settings.set(RING, false);
        assertEquals(1, shapes().size());
        settings.set(LABEL, false);
        assertTrue(shapes().isEmpty());
        settings.set(RING, true);
        assertEquals(48, shapes().size());
        settings.set(Setting.toggle("fishing.totem.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(OWNER).isEmpty());
    }

    @Test
    void islandChangeResetsWithoutExpiry() {
        stack(0, "Me", "45s");
        island("crimson_isle");
        assertTrue(shapes().isEmpty());
        assertTrue(ended.isEmpty());
        for (var key : List.of(SECONDS, OWNER, OWN, IN_RANGE, DISTANCE, CATCHES, COUNT, CARD)) {
            assertTrue(values.get(key).isEmpty());
        }
    }
}
