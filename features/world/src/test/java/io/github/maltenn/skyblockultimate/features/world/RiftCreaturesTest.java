package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.RiftCreatures.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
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
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RiftCreaturesTest {
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private ValuePublisher<SkyblockItem> hand;
    private long now;
    private Look look = new Look(0, 0);
    private final SeenEntity larva = new SeenEntity(1, SeenEntity.HEAD,
            "texture:" + LARVA_TEXTURES.defaultValue(), 0, 64, 3, .5, 2, 4L);

    @BeforeEach
    void boot(@TempDir Path folder) {
        // Isolate demand from other world features that always request mobs in the Rift.
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                m.features().stream().filter(f -> f.id().equals(Id.of("world.rift_creatures"))).toList()))
                .toArray(ModuleDescriptor[]::new);
        assertEquals(List.of(LARVA, ODONATA, RANGE, MAX_MARKS, OUTLINE, HOLD_TIMER, BOTTLE_RANGE,
                FACING_DEGREES, LEARN, LARVA_TEXTURES, ODONATA_TEXTURES),
                modules[0].features().getFirst().settings().get());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), modules);
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(new Vec3(0, 64, 0)); }
            @Override public Optional<Look> look() { return Optional.ofNullable(look); }
        });
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        hand = values.publish(SkyblockValues.HELD_ITEM);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("rift");
    }

    @AfterEach
    void clean() { assertEquals(List.of(), game.errors()); }

    private void island(String name) { game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, name, null)); }

    private void equip(String id) {
        hand.set(new SkyblockItem(id, Optional.empty(), id, List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of()));
    }

    private SeenEntity bug(int id, double x) {
        return new SeenEntity(id, SeenEntity.HELD_HEAD, "texture:ab", x, 64.57, 2, .5, 2, 4L);
    }

    private void read(SeenEntity... entities) {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(entities)));
    }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    private void quiet() {
        assertFalse(game.session().mobs().wanted());
        assertTrue(shapes().isEmpty());
        for (var key : List.of(LARVAS, LARVA_DISTANCE, ODONATAS, ODONATA_DISTANCE, HOLD))
            assertTrue(values.get(key).isEmpty());
    }

    @Test
    void requestsOnlyForEnabledToolsAndRefreshesOnHandAndSettingsChanges() {
        read(larva);
        quiet();
        equip("LARVA_HOOK");
        assertTrue(game.session().mobs().wanted());
        read(larva, bug(2, 0));
        assertEquals(1L, values.get(LARVAS).orElseThrow());
        assertEquals(3.0, values.get(LARVA_DISTANCE).orElseThrow());
        assertEquals(1, shapes().size());
        var outline = assertInstanceOf(Shape.Outline.class, shapes().getFirst());
        assertFalse(outline.throughWalls());
        assertFalse(outline.filled());
        assertEquals(0xC058C4FF, outline.argb());
        assertEquals(65.4, outline.box().min().y());
        equip("EMPTY_ODONATA_BOTTLE");
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(LARVAS).isEmpty());
        settings.set(ODONATA_TEXTURES, " AB , cd");
        assertEquals(1L, values.get(ODONATAS).orElseThrow());
        assertEquals(2.1, values.get(ODONATA_DISTANCE).orElseThrow());
        var faced = assertInstanceOf(Shape.Outline.class, shapes().getFirst());
        assertEquals(0xC0B78CFF, faced.argb());
        assertFalse(faced.throughWalls());
        settings.set(OUTLINE, false);
        assertTrue(shapes().isEmpty());
        assertEquals(1L, values.get(ODONATAS).orElseThrow());
        settings.set(OUTLINE, true);
        settings.set(HOLD_TIMER, false);
        assertEquals(1, shapes().size());
        settings.set(LARVA_TEXTURES, "ab");
        assertTrue(shapes().isEmpty());
        settings.set(ODONATA, false);
        quiet();
        equip("LARVA_HOOK");
        settings.set(LARVA, false);
        quiet();
        equip("OTHER");
        quiet();
    }

    @Test
    void holdLabelAndTriggerStopOnLookAway() {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(HELD, events::add);
        settings.set(ODONATA_TEXTURES, "ab");
        equip("EMPTY_ODONATA_BOTTLE");
        read(bug(2, 0));
        now = 1400;
        read(bug(2, 0));
        var label = assertInstanceOf(Shape.Label.class, shapes().getLast());
        assertEquals("1.4s", label.text());
        assertEquals(0xFFFFFFFF, label.argb());
        assertFalse(label.throughWalls());
        now = 3200;
        read(bug(2, 0));
        read(bug(2, 0));
        label = assertInstanceOf(Shape.Label.class, shapes().getLast());
        assertEquals("3.0s", label.text());
        assertEquals(0xFF6EE7A0, label.argb());
        assertEquals(3.0, values.get(HOLD).orElseThrow());
        assertEquals(List.of(Map.of("seconds", 3.0)), events);
        look = new Look(90, 0);
        read(bug(2, 0));
        assertEquals(1, shapes().size());
        assertTrue(values.get(HOLD).isEmpty());
        look = new Look(0, 0);
        read(bug(2, 0));
        assertEquals(0.0, values.get(HOLD).orElseThrow());
        hand.clear();
        quiet();
    }

    @Test
    void learnsFromFreshReadsAndForgetsOnProfileChange() {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(LEARNED, events::add);
        equip("EMPTY_ODONATA_BOTTLE");
        for (int i = 0; i < 3; i++) {
            now += 5000;
            settings.set(MAX_MARKS, 5L + i);
            assertTrue(events.isEmpty());
            read(bug(2, i), bug(3, 3), bug(4, 4));
        }
        assertEquals(3L, values.get(ODONATAS).orElseThrow());
        assertEquals(List.of(Map.of("kind", "odonata", "texture", "ab")), events);
        hand.clear();
        quiet();
        assertEquals("ab", values.get(ODONATA_TEXTURE).orElseThrow());
        island("hub");
        equip("EMPTY_ODONATA_BOTTLE");
        read(bug(2, 0));
        quiet();
        island("the_rift");
        read(bug(2, 0));
        assertEquals("ab", values.get(ODONATA_TEXTURE).orElseThrow());
        assertEquals(1L, values.get(ODONATAS).orElseThrow());
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Apple"), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000001"), false));
        read(bug(2, 0));
        assertTrue(values.get(ODONATA_TEXTURE).isEmpty());
        assertTrue(shapes().isEmpty());
    }

    @Test
    void learnsReplacementLarvaOnceAndKeepsItAcrossServerChanges() {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(LEARNED, events::add);
        equip("LARVA_HOOK");
        var heads = List.of(2, 3, 4).stream().map(id ->
                new SeenEntity(id, SeenEntity.HEAD, "texture:cc", id, 64, 0, .5, 2, 4L))
                .toArray(SeenEntity[]::new);
        for (int i = 0; i < 4; i++) {
            read(heads);
            now += 5000;
        }
        assertEquals(List.of(Map.of("kind", "larva", "texture", "cc")), events);
        assertEquals(3L, values.get(LARVAS).orElseThrow());
        var group = shapes();
        read(heads);
        assertSame(group, shapes());
        game.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "rift", null));
        assertTrue(shapes().isEmpty());
        assertEquals("cc", values.get(LARVA_TEXTURE).orElseThrow());
        read(heads);
        assertEquals(3, shapes().size());
    }

    @Test
    void learnedSkinSurvivesAWarp() {
        String id = "00000000-0000-0000-0000-000000000001";
        game.warp("mini1A", "rift", "Apple", id);
        equip("EMPTY_ODONATA_BOTTLE");
        for (int i = 0; i < 3; i++) {
            now += 5000;
            read(bug(2, i), bug(3, 3), bug(4, 4));
        }
        assertEquals("ab", values.get(ODONATA_TEXTURE).orElseThrow());
        game.warp("mini2B", "hub", "Apple", id);
        game.warp("mini3C", "rift", "Apple", id);
        read(bug(2, 0));
        assertEquals("ab", values.get(ODONATA_TEXTURE).orElseThrow());
        assertEquals(1L, values.get(ODONATAS).orElseThrow());
        game.warp("mini4D", "rift", "Banana", "00000000-0000-0000-0000-000000000002");
        assertTrue(values.get(ODONATA_TEXTURE).isEmpty());
    }

    @Test
    void serverIslandAndFeatureTransitionsClearMarks() {
        equip("LARVA_HOOK");
        read(larva);
        game.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "rift", null));
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(LARVAS).isEmpty());
        read(larva);
        assertEquals(1, shapes().size());
        island("hub");
        quiet();
        island("rift");
        read(larva);
        assertEquals(1, shapes().size());
        settings.set(Setting.toggle("world.rift_creatures.enabled", true), false);
        game.kernel().features().refresh();
        quiet();
    }
}
