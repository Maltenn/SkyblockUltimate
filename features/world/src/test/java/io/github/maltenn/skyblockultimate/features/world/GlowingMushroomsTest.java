package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class GlowingMushroomsTest {
    private ReplayHarness game;
    private int packets, changes, found;
    private boolean available = true;
    private boolean hidden;
    private static final Vec3 FEET = new Vec3(.5, 64, .5);

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().setParticles(new Particles() {
            public boolean available() { return true; }
            public Subscription watch(Set<String> ids) { return () -> {}; }
            public boolean sentAvailable() { return available; }
            public Subscription watchSent(Set<String> ids) {
                if (!ids.contains(MushroomSignals.EFFECT)) return () -> {};
                packets++;
                return () -> packets--;
            }
        });
        game.services().setBlockChanges(new BlockChanges() {
            public boolean available() { return true; }
            public Subscription watch(Set<String> ids) {
                if (!ids.equals(MushroomSignals.BLOCKS)) return () -> {};
                changes++;
                return () -> changes--;
            }
        });
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(FEET); }
        });
        game.services().setVisibleBlocks(new VisibleBlocks() {
            public boolean available() { return true; }
            public Optional<BlockCube> cube(Vec3 p, int low, int high) {
                if (hidden || low != 0 || high != 0) return Optional.empty();
                return Optional.of(new BlockCube(p, List.of(new TargetBlock("minecraft:red_mushroom", p))));
            }
        });
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().equals("world.mushroom_found")) found++;
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
    }

    @AfterEach
    void healthy() { assertEquals(List.of(), game.errors()); }

    private void enter(String mode, String area) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 m1A"), GameText.of("\u23e3 " + area))));
    }

    private void packet() {
        game.kernel().events().post(new ParticleSent(MushroomSignals.EFFECT, FEET.add(12, .1, 0), FEET, 1, false, 0));
        game.ticks(5);
    }

    private void empty() {
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertTrue(game.session().values().get(GlowingMushrooms.VISIBLE).isEmpty());
        assertTrue(game.session().values().get(GlowingMushrooms.NEAREST).isEmpty());
    }

    @Test
    void scopeAndSwitch() {
        enter("hub", MushroomSignals.AREA);
        packet();
        empty();
        enter("farming_1", "The Barn");
        packet();
        empty();
        available = false;
        enter("farming_1", MushroomSignals.AREA);
        packet();
        assertEquals(0, packets + changes + found);
        available = true;
        game.ticks(5);
        assertEquals(1, packets);
        assertEquals(1, changes);
        packet();
        assertEquals(1, found);
        enter("farming_1", "The Barn");
        assertEquals(0, packets + changes);
        empty();
        enter("farming_islands", MushroomSignals.AREA);
        packet();
        assertEquals(2, found);
        game.kernel().services().get(Settings.class).set(Setting.toggle("world.glowing_mushrooms.enabled", true), false);
        game.kernel().features().refresh();
        assertEquals(0, packets + changes);
        empty();
    }

    @Test
    void visibilityRemovalAndWarp() {
        enter("farming_1", MushroomSignals.AREA);
        hidden = true;
        packet();
        empty();
        assertEquals(0, found);
        hidden = false;
        game.ticks(10);
        assertEquals(1, found);
        assertEquals(12.0, game.session().values().get(GlowingMushrooms.NEAREST).orElseThrow());
        assertEquals(1L, game.session().values().get(GlowingMushrooms.VISIBLE).orElseThrow());
        var outline = assertInstanceOf(Shape.Outline.class, game.services().worldShapes().shapes().getFirst());
        assertFalse(outline.throughWalls());
        game.kernel().events().post(new BlockChanged("minecraft:red_mushroom", "minecraft:air", new Vec3(12, 64, 0), 0));
        empty();
        packet();
        assertEquals(2, found);
        game.warp("mini2B", "farming_1", "Apple", "00000000-0000-0000-0000-000000000001").ticks(5);
        empty();
        assertEquals(2, found);
    }
}
