package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaBurrows.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.ParticleSeen;
import io.github.maltenn.skyblockultimate.api.world.Particles;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DianaBurrowsTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private ValuePublisher<SkyblockItem> held;
    private int opens, closes;
    private long now;
    private Vec3 feet = new Vec3(.5, 70, .5);
    private final Vec3 target = new Vec3(12.5, 70, .5);
    private final List<Map<String, Object>> found = new ArrayList<>(), cleared = new ArrayList<>();

    private void start(boolean available) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().settings();
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        game.services().setParticles(new Particles() {
            public boolean available() { return available; }
            public Subscription watch(Set<String> types) {
                assertEquals(BurrowParticles.ALL, types);
                opens++;
                return () -> closes++;
            }
        });
        game.services().triggers().listen(FOUND, found::add);
        game.services().triggers().listen(CLEARED, cleared::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mini1A", "hub");
        held = values.publish(SkyblockValues.HELD_ITEM);
        assertEquals(0, opens);
        equip();
    }

    private void equip() { held.set(SpadeCheckTest.item("ANCESTRAL_SPADE", "")); }

    private void location(String server, String island) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, island, null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/17/26 " + server))));
    }

    @AfterEach
    void clean() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void puff(String type) {
        for (int i = -2; i <= 2; i++)
            game.kernel().events().post(new ParticleSeen(type, target.add(i * .18, .1, 0), now));
    }

    private void treasure() {
        for (int i = 0; i < 2; i++) {
            now += 500;
            puff(BurrowParticles.ENCHANT);
            puff(BurrowParticles.TREASURE);
        }
    }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    private String hud() {
        game.hud().setExpanded(true);
        var canvas = new TextCanvas(200, 100);
        game.hud().frame(canvas, new HudSpace(1200, 900, 1, 1), Map.of(), null);
        return canvas.toString();
    }

    @Test
    void markersSettingsAndDig() {
        start(true);
        assertEquals(1, opens);
        treasure();
        assertEquals(4, shapes().size());
        var box = assertInstanceOf(Shape.Outline.class, shapes().get(0));
        assertEquals(0xFFE0AF68, box.argb());
        assertFalse(box.throughWalls());
        assertEquals(new Shape.Beam(target, box.argb()), shapes().get(1));
        assertEquals(new Shape.Label(target.add(0, 1.5, 0), "1 · Treasure", box.argb(), false, true), shapes().get(2));
        assertEquals(new Shape.Line(feet.add(0, 1.62, 0), target, box.argb(), false), shapes().get(3));
        assertEquals(1L, values.get(KNOWN).orElseThrow());
        assertEquals(1L, values.get(TREASURE).orElseThrow());
        assertEquals(12L, values.get(DISTANCE).orElseThrow());
        assertEquals("treasure", values.get(NEXT).orElseThrow());
        assertEquals(1, found.size());
        assertEquals("treasure", found.getFirst().get("kind"));
        assertTrue(game.alerts().isEmpty());
        assertTrue(hud().contains("Treasure"));
        settings.set(THROUGH_WALLS, true);
        assertTrue(((Shape.Line) shapes().getLast()).throughWalls());
        assertTrue(((Shape.Outline) shapes().getFirst()).throughWalls());
        settings.set(BEAMS, false);
        assertEquals(3, shapes().size());
        assertTrue(game.services().worldShapes().tagged().stream().anyMatch(group -> "diana".equals(group.category())));
        settings.set(LINE, false);
        assertEquals(2, shapes().size());
        settings.set(OUTLINE, false);
        settings.set(COLOR_TREASURE, "012345");
        assertEquals(List.of(new Shape.Label(target.add(0, 1.5, 0), "1 · Treasure", 0xFF012345, true, true)), shapes());
        feet = target;
        game.accept(new Facts.Chat(GameText.of("You dug out a Griffin Burrow! (1/4)"), false));
        assertEquals("dug", cleared.getFirst().get("reason"));
        assertTrue(shapes().isEmpty());
        assertEquals(0L, values.get(KNOWN).orElseThrow());
        assertTrue(values.get(NEXT).isEmpty());
        assertTrue(values.get(DISTANCE).isEmpty());
    }

    @Test
    void graceRitualAndIsland() {
        start(true);
        treasure();
        held.clear();
        now += 2999;
        game.ticks(4);
        assertEquals(0, closes);
        now += 5000;
        game.ticks(4);
        assertEquals(1, closes);
        assertEquals(4, shapes().size());
        equip();
        assertEquals(2, opens);
        var ritual = values.publish(RITUAL);
        ritual.set(false);
        assertEquals(2, closes);
        treasure();
        assertTrue(shapes().isEmpty());
        ritual.clear();
        treasure();
        assertEquals(4, shapes().size());
        location("mini1A", "garden");
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(KNOWN).isEmpty());
        assertEquals(opens, closes);
    }

    @Test
    void lobbyAndFeatureReset() {
        start(true);
        treasure();
        location("mini2B", "hub");
        assertTrue(shapes().isEmpty());
        equip();
        treasure();
        assertEquals(4, shapes().size());
        settings.set(Setting.toggle("world.diana_burrows.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(KNOWN).isEmpty());
        assertEquals(opens, closes);
    }

    @Test
    void hints() {
        start(false);
        assertEquals(0, opens);
        assertTrue(hud().contains("Particles unavailable"));
    }

    @Test
    void plainThenTypedAndOnlyOneNotice() {
        start(true);
        held.clear();
        assertTrue(hud().contains("Hold the spade to scan"));
        equip();
        settings.set(ALERT, true);
        settings.set(SOUND, true);
        puff(BurrowParticles.ENCHANT);
        now += 500;
        puff(BurrowParticles.ENCHANT);
        game.ticks(4);
        assertEquals("unknown", found.getFirst().get("kind"));
        assertTrue(hud().contains("Burrow found"));
        now += 2200;
        puff(BurrowParticles.START);
        now += 500;
        puff(BurrowParticles.START);
        assertEquals(2, found.size());
        assertEquals("unknown", found.getLast().get("from"));
        assertEquals("start", found.getLast().get("kind"));
        assertEquals(List.of("sound PING"), game.alerts());
    }
}
