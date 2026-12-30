package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.CapsuleHelper.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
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
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CapsuleHelperTest {
    private static final SkyblockItem TOOL = item("CRITTER_CAPSULE", 1);
    private static SkyblockItem item(String id, int count) {
        return new SkyblockItem(id, Optional.empty(), "Capsule", List.of(),
            count, Optional.empty(), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(),
            List.of(), Optional.empty(), Map.of());
    }
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private ValuePublisher<SkyblockItem> held;
    private Tracker tracker;

    @BeforeEach void start(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(),
                m.dependsOn(), m.features().stream().filter(f -> f.id().equals(Id.of("foraging.capsule"))).toList()));
        game = ReplayHarness.withServices(folder, () -> now, modules.toArray(ModuleDescriptor[]::new));
        // Everything the marks can say. What the player gets by default is in the platform's MarksTest.
        game.kernel().settings().set(CapsuleHelper.MARK, "name");
        settings = game.kernel().services().get(Settings.class);
        values = game.kernel().services().get(Values.class);
        held = values.publish(SkyblockValues.HELD_ITEM);
        tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("foraging_capsule"));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "safari", null));
    }

    @AfterEach void healthy() {
        assertTrue(game.alerts().isEmpty(), game.alerts().toString());
        marks();
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void toggle(boolean on) {
        settings.set(Setting.toggle("foraging.capsule.enabled", true), on);
        game.kernel().features().refresh();
    }

    private List<Map<String, Object>> listen(String name) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("foraging.capsule_" + name), events::add);
        return events;
    }


    private static final String THROW_LINE = "You threw a Critter Capsule at the Strongarm!";
    private static final String ESCAPE = "The Strongarm escaped your Critter Capsule!";
    private static final String CATCH = "CAPTURE! You caught a Strongarm and gained a Strongarm Shard!";

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void move(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    private void advance(int millis) {
        now = now.plusMillis(millis);
        game.ticks(millis / 50);
    }

    private List<Shape> marks() {
        var shapes = game.services().worldShapes().shapes();
        for (var shape : shapes) {
            if (shape instanceof Shape.Outline outline) {
                assertFalse(outline.throughWalls());
                assertFalse(outline.filled());
            } else {
                var label = assertInstanceOf(Shape.Label.class, shape);
                assertFalse(label.throughWalls());
                assertFalse(label.showDistance());
            }
        }
        return shapes;
    }

    private void see(double x) {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(1, SeenEntity.NAME_TAG, "\uE087 Strongarm", x, 65, 0, 1, 2))));
    }

    private void aim() {
        held.set(TOOL);
        see(5);
        game.kernel().events().post(new ItemUsed(TOOL, new Vec3(0, 65, 0), new Vec3(1, 0, 0), now.toEpochMilli()));
    }

    private String card() {
        return CapsuleCard.render(values).toString();
    }

    private void quiet() {
        assertEquals(Element.EMPTY, CapsuleCard.render(values));
        assertTrue(marks().isEmpty());
        assertTrue(values.get(STATE).isEmpty());
    }

    @Test void attemptAndResults() {
        var thrown = listen("thrown");
        var escaped = listen("escaped");
        var caught = listen("caught");
        aim();
        quiet();
        assertTrue(thrown.isEmpty());
        chat(THROW_LINE);
        assertTrue(card().contains("Strongarm"));
        assertEquals("Strongarm", values.get(TARGET).orElseThrow());
        assertEquals("catching", values.get(STATE).orElseThrow());
        assertEquals(2, marks().size());
        assertInstanceOf(Shape.Outline.class, marks().getFirst());
        assertInstanceOf(Shape.Label.class, marks().getLast());
        assertEquals(List.of(Map.of("critter", "Strongarm", "marked", true, "throw", 1)), thrown);
        var original = marks();
        see(10);
        assertEquals(original, marks());
        held.clear();
        advance(2000);
        assertTrue(card().contains("Waiting 2s"));
        chat(ESCAPE);
        assertTrue(marks().isEmpty());
        assertEquals(1, escaped.size());
        assertEquals(2.0, escaped.getFirst().get("seconds"));
        advance(2950);
        assertTrue(card().contains("Escaped"));
        advance(50);
        quiet();
        aim();
        chat(THROW_LINE);
        assertEquals(2L, values.get(THROW).orElseThrow());
        advance(1000);
        chat(CATCH);
        assertEquals(1, caught.size());
        assertTrue(marks().isEmpty());
        assertTrue(card().contains("Caught"));
        assertEquals(1L, values.get(CAUGHT_SESSION).orElseThrow());
        assertEquals(1L, values.get(ESCAPED_SESSION).orElseThrow());
        assertEquals(2L, values.get(THROWN_SESSION).orElseThrow());
        assertEquals(50.0, values.get(CATCH_RATE).orElseThrow());
        advance(3000);
        quiet();
    }

    @Test void unrelatedMessagesAndNoPosition() {
        chat(CATCH);
        chat(ESCAPE);
        chat("CAPTURE! You found Hideyho, and as a reward he gave you a Hideyho Shard!");
        quiet();
        assertTrue(values.get(CATCH_RATE).isEmpty());
        chat(THROW_LINE);
        assertTrue(card().contains("Strongarm"));
        assertTrue(marks().isEmpty());
        chat("You threw a Critter Capsule at the Areita!");
        assertTrue(card().contains("Catching 2"));
        chat(ESCAPE);
        assertEquals("Areita", values.get(TARGET).orElseThrow());
        advance(20000);
        quiet();
    }

    @Test void settingsAndTimeout() {
        held.set(item("MASTERFUL_CRITTER_CAPSULE", 1));
        see(5);
        chat(THROW_LINE);
        settings.set(MARK, "outline");
        assertEquals(1, marks().size());
        settings.set(COLOR, "abcdef");
        assertEquals(0xFFABCDEF, ((Shape.Outline) marks().getFirst()).argb());
        settings.set(COLOR, "oops");
        assertNotEquals(0xFFABCDEF, ((Shape.Outline) marks().getFirst()).argb());
        settings.set(MARKER, false);
        assertTrue(marks().isEmpty());
        assertTrue(card().contains("Strongarm"));
        assertEquals(0L, values.get(MARKED).orElseThrow());
        settings.set(MARKER, true);
        assertEquals(1, marks().size());
        settings.set(TIMEOUT_SECONDS, 5L);
        advance(5000);
        quiet();
        assertTrue(values.get(CATCH_RATE).isEmpty());
        settings.set(RESULT_CARD, false);
        chat(THROW_LINE);
        chat(CATCH);
        assertTrue(values.get(CapsuleCard.KEY).isEmpty());
        assertEquals("caught", values.get(STATE).orElseThrow());
        advance(3000);
        quiet();
    }

    @Test void rarityColorsAndCrosshairLine() {
        aim();
        chat(THROW_LINE);
        // Strongarm is common, so white.
        assertEquals(0xFFFFFFFF, ((Shape.Outline) marks().getFirst()).argb());
        settings.set(RARITY_COLORS, false);
        assertEquals(CritterKind.BIRRIES.argb(), ((Shape.Outline) marks().getFirst()).argb());
        settings.set(CROSSHAIR_LINE, true);
        var shapes = game.services().worldShapes().shapes();
        assertEquals(new Shape.Lead(((Shape.Outline) shapes.getFirst()).box().center(), CritterKind.BIRRIES.argb()),
                shapes.get(1));
        settings.set(CROSSHAIR_LINE, false);
    }

    @Test void learningAndSureCatches() {
        for (int i = 0; i < 6; i++) {
            aim();
            chat(THROW_LINE);
            assertEquals(i >= 3, values.get(SECONDS_LEFT).isPresent());
            assertEquals(i >= 3, card().contains("About 1.5s left"));
            assertFalse(card().contains("This critter"), "only with the details key");
            assertEquals(i == 5, marks().isEmpty());
            if (i == 5) {
                settings.set(SKIP_SURE, false);
                assertEquals(2, marks().size());
                settings.set(SKIP_SURE, true);
            }
            advance(1500);
            if (i >= 3) assertTrue(card().contains("Any moment"));
            chat(i == 5 ? ESCAPE : CATCH);
        }
        aim();
        chat(THROW_LINE);
        assertEquals(2, marks().size());
        advance(100);
        assertEquals(1.4, values.get(SECONDS_LEFT).orElseThrow());
        values.publish(HudWidget.EXPANDED).set(true);
        assertTrue(card().contains("This critter"));
    }

    private void inventory(int n) {
        game.kernel().events().post(new InventorySnapshot(Map.of(1, item("CRITTER_CAPSULE", n - 1),
                2, TOOL, 3, item("MASTERFUL_CRITTER_CAPSULE", 2))));
    }

    @Test void lowWarning() {
        var warnings = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("foraging.capsules_low"), warnings::add);
        assertTrue(values.get(LEFT).isEmpty());
        inventory(3);
        assertEquals(3L, values.get(LEFT).orElseThrow());
        assertEquals(2L, values.get(MASTERFUL_LEFT).orElseThrow());
        advance(6000);
        assertTrue(warnings.isEmpty());
        inventory(4);
        inventory(3);
        advance(4000);
        inventory(4);
        advance(2000);
        assertTrue(warnings.isEmpty());
        chat(THROW_LINE);
        inventory(3);
        advance(6000);
        assertTrue(warnings.isEmpty());
        chat(CATCH);
        advance(4950);
        assertTrue(warnings.isEmpty());
        advance(50);
        assertEquals(List.of(Map.of("left", 3L)), warnings);
        assertEquals("3 Critter Capsules left", values.get(Id.of("sbu.alert.line")).orElseThrow());
        inventory(2);
        advance(6000);
        assertEquals(1, warnings.size());
        inventory(5);
        inventory(3);
        advance(5000);
        assertEquals(2, warnings.size());
    }

    private void inactive() {
        quiet();
        for (var key : List.of(TARGET, THROW, STATE, MARKED, LEFT, MASTERFUL_LEFT, SECONDS_LEFT,
                THROWN_SESSION, CAUGHT_SESSION, ESCAPED_SESSION, CATCH_RATE, CapsuleCard.KEY)) {
            assertTrue(values.get(key).isEmpty(), key.toString());
        }
    }

    @Test void scopeAndSwitch() {
        aim();
        inventory(6);
        chat(THROW_LINE);
        for (String mode : List.of("hub", "foraging_2")) {
            move(mode);
            inactive();
            aim();
            chat(THROW_LINE);
            inactive();
        }
        move("safari");
        aim();
        chat(THROW_LINE);
        assertEquals(2, marks().size());
        toggle(false);
        inactive();
    }

    @Test void profiles() {
        String first = "Profile ID: 11111111-1111-1111-1111-111111111111";
        chat(first);
        aim();
        chat(THROW_LINE);
        chat(CATCH);
        chat(THROW_LINE);
        chat("Profile ID: 22222222-2222-2222-2222-222222222222");
        quiet();
        assertEquals(0, tracker.total("caught_strongarm"));
        chat(THROW_LINE);
        chat(ESCAPE);
        chat(first);
        assertEquals(1, tracker.total("caught_strongarm"));
        assertEquals(0, tracker.total("escaped_strongarm"));
    }

    @Test void disarmAndRange() {
        aim();
        held.clear();
        chat(THROW_LINE);
        assertTrue(marks().isEmpty());
        chat(ESCAPE);
        held.set(TOOL);
        see(49);
        chat(THROW_LINE);
        assertTrue(marks().isEmpty());
    }

    @Test
    void oneCapsuleIsNotCapsules() {
        inventory(4);
        chat(THROW_LINE);
        inventory(1);
        chat(CATCH);
        advance(6000);
        assertEquals("1 Critter Capsule left", values.get(Id.of("sbu.alert.line")).orElseThrow());
    }
}
