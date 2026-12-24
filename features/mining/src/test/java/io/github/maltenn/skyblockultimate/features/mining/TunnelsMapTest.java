package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.mining.TunnelsMap.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

class TunnelsMapTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private Vec3 feet = new Vec3(300, 100, 300);
    private long now;
    private String server;


    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var feature = module.features().stream().filter(f -> f.id().equals(Id.of("mining.tunnels_map")))
                .findFirst().orElseThrow();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new ModuleDescriptor(module.id(), module.dependsOn(), List.of(feature)));
        settings = game.kernel().settings();
        values = game.session().values();
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
            @Override public Optional<Look> look() { return Optional.of(new Look(0, 0)); }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        lobby("mini12B");
    }

    private void lobby(String server) {
        this.server = server;
        game.accept(new Facts.Location(server, "SKYBLOCK", null, "mining_3", null));
        area("Glacite Tunnels");
    }

    private void area(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 m" + server.substring(4)), GameText.of("⏣ " + name))));
    }

    private TunnelsMapModel sample() {
        now += 200;
        game.ticks(4);
        return values.get(CARD).orElseThrow();
    }

    @AfterEach void silent() {
        assertEquals(List.of(), game.errors());
        assertEquals(List.of(), game.alerts());
    }

    @Test void walkJumpLeaveAndRestore() {
        var widget = game.hud().widget(Id.of("mining.tunnels_map"));
        assertSame(sample(), sample());
        assertSame(Element.EMPTY, widget.content().apply(values));
        assertTrue(values.get(CELL_VALUE).isEmpty());
        for (int i = 1; i <= 5; i++) {
            feet = feet.add(6, 0, 0);
            assertEquals(i + 1, sample().count());
        }
        assertTrue(widget.happening().test(values));
        assertNotSame(Element.EMPTY, widget.content().apply(values));
        feet = feet.add(200, 0, 0);
        assertEquals(7, sample().count());
        assertEquals(7L, values.get(KNOWN).orElseThrow());
        area("Dwarven Mines");
        game.ticks(4);
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(values.get(KNOWN).isEmpty());
        area("Great Glacite Lake");
        assertEquals(7, sample().count());
        assertSame(Element.EMPTY, widget.content().apply(values));
        lobby("mini34C");
        sample();
        assertTrue(values.get(CELL_VALUE).isEmpty());
    }

    @Test void savesAndReloads() {
        sample();
        assertEquals("", settings.get(LEARNED));
        now = 30000;
        sample();
        String first = settings.get(LEARNED);
        assertFalse(first.isBlank());
        feet = feet.add(20, 0, 0);
        sample();
        assertEquals(first, settings.get(LEARNED));
        game.accept(new Facts.Location("mini34C", "SKYBLOCK", null, "hub", null));
        game.ticks(4);
        assertTrue(values.get(KNOWN).isEmpty());
        assertEquals(2, TunnelsFootprint.load(settings.get(LEARNED)).size());
        lobby("mini12B");
        assertEquals(2, sample().count());
        assertTrue(values.get(CELL_VALUE).isEmpty());
    }

    @Test void readsOtherSettingsLive() {
        values.publish(TunnelGems.WANTED).set("Onyx");
        settings.set(TunnelGems.LEARNED, "onyx|312|100|300|312|100|300|312|100|300|4");
        var hint = sample().caption();
        assertEquals("Onyx", hint.name());
        assertEquals(12, hint.meters());
        settings.set(TunnelGems.LEARNED, "");
        assertEquals(249, sample().caption().meters(), "the nearest bundled place");
        settings.set(CommissionRoute.LEARNED, "mining_3|Glacite Onyx|312|100|300|2");
        assertEquals(Tone.ACCENT.color(), sample().local().colors().get(338));
        game.services().waypoints().put("mining_3", new Waypoint("cr Glacite Onyx", 324, 100, 300, -1));
        var colors = sample().local().colors();
        assertEquals(TunnelsMapModel.UNKNOWN, colors.get(338));
        assertEquals(Tone.ACCENT.color(), colors.get(340));
    }

    @Test void bundledPlacesWithoutADouble() {
        feet = new Vec3(5.5, 128, 308.5);
        long all = sapphires("33");
        assertTrue(all > 1);
        assertEquals(0, sapphires("66"));
        assertSame(Element.EMPTY, TunnelsMapCard.render(new TunnelsMapModel(null, null, 3, "", "", "", null,
                List.of(), null, 0, 0, false, false), false), "nothing before the first step");
        settings.set(TunnelGems.LEARNED, "sapphire|-9|129|325|-8|130|326|-7.0|129.0|325.0|4");
        assertEquals(1, sapphires("66"));
        assertEquals(all - 1, sapphires("33"));
        settings.set(TunnelGems.LEARNED, "");
        assertEquals(all, sapphires("33"));
        settings.set(CommissionRoute.LEARNED, "mining_3|Glacite Sapphire|-5|128|322|2");
        assertEquals(all - 1, sapphires("33"), "the commission mark is there");
        settings.set(VEINS, false);
        settings.set(CommissionRoute.LEARNED, "");
        assertEquals(0, sapphires("33"));
    }

    @Test void knownGroundFromTheFirstVisit() {
        var paths = game.kernel().services().get(WalkedPaths.class);
        paths.learn(Id.of("test.paths"));
        paths.mapped(Id.of("test.paths"));
        feet = new Vec3(5.5, 128, 308.5);
        settings.set(LEARN, false);
        settings.set(SHOW, "always");
        long faint = ground();
        assertTrue(faint > 40, "cells of the Tunnels around the player: " + faint);
        assertEquals(0, sample().count());
        assertTrue(values.get(KNOWN).isEmpty());
        assertNotSame(Element.EMPTY, TunnelsMapCard.render(sample(), true));
        assertEquals("", settings.get(LEARNED));
        game.warp("mini56D", "mining_3", "Apple", "00000000-0000-0000-0000-000000000001");
        server = "mini56D";
        area("Glacite Tunnels");
        assertEquals(faint, ground(), "again after a warp");
        settings.set(LEARN, true);
        assertEquals(1, sample().count());
        settings.set(GROUND, false);
        assertEquals(0, ground());
    }

    /** The whole map, both faint colours. */
    private long ground() {
        game.ticks(4);
        return sample().fitted().colors().stream()
                .filter(c -> c.equals(TunnelsMapModel.GROUND) || c.equals(TunnelsMapModel.GROUND_FAR)).count();
    }

    private long sapphires(String alpha) {
        var color = ColorRef.argb(Integer.parseInt(alpha, 16) << 24 | TunnelGems.rgb(Gem.Type.SAPPHIRE));
        return sample().local().colors().stream().filter(color::equals).count();
    }

    @Test void frozenFootprintAndLevels() {
        settings.set(LEARN, false);
        settings.set(SHOW, "always");
        assertSame(Element.EMPTY, TunnelsMapCard.render(sample(), true));
        settings.set(LEARNED, "v1;1e,1e,0,28,34");
        assertEquals("upper", sample().level());
        feet = feet.add(0, -20, 0);
        assertEquals("lower", sample().level());
        assertEquals("lower", values.get(LEVEL).orElseThrow());
        settings.set(LEARNED, "");
        assertEquals(0, sample().count());
        assertTrue(values.get(KNOWN).isEmpty());
    }

    @Test void coldAndPortal() {
        area("Dwarven Base Camp");
        sample();
        feet = feet.add(30, 0, 0);
        area("Glacite Tunnels");
        var cold = values.publish(Cold.LEVEL);
        cold.set(49L);
        assertNull(sample().camp());
        cold.set(50L);
        assertEquals(27, sample().camp().meters());
        assertTrue(values.get(CAMP_DIRECTION).isPresent());
        assertEquals(27L, values.get(CAMP_DISTANCE).orElseThrow());
        lobby("mini34C");
        sample();
        assertTrue(values.get(PINNED).isEmpty());
        var seconds = values.publish(Mineshafts.PORTAL);
        seconds.set(30L);
        assertTrue(sample().portal());
        assertTrue(values.get(PORTAL_VALUE).orElseThrow());
        feet = feet.add(6, 0, 0);
        seconds.set(29L);
        assertEquals(Tone.WARNING.color(), sample().local().colors().get(335));
        seconds.clear();
        area("Dwarven Base Camp");
        assertFalse(sample().portal());
        assertTrue(values.get(CAMP_DISTANCE).isEmpty());
        assertTrue(values.get(PORTAL_VALUE).isEmpty());
    }
}
