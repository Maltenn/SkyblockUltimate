package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.mining.HollowsMap.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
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

class HollowsMapTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private Vec3 feet = new Vec3(300, 100, 300);
    private long now;
    private int changes;

    @BeforeEach void start(@TempDir Path folder) {
        assertEquals(MiningTab.CRYSTAL_HOLLOWS, Islands.id("crystal_hollows"));
        var module = new GeneratedModule().modules().getFirst();
        var feature = module.features().stream().filter(f -> f.id().equals(Id.of("mining.hollows_map")))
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
        game.services().triggers().listen(CHANGED, data -> changes++);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        lobby("mini12B");
    }

    private void lobby(String server) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, "crystal_hollows", null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 m" + server.substring(4)), GameText.of("⏣ Jungle"))));
    }

    private HollowsMapModel sample() {
        now += 200;
        game.ticks(4);
        return values.get(CARD).orElseThrow();
    }

    @AfterEach void silent() {
        assertEquals(List.of(), game.errors());
        assertEquals(List.of(), game.alerts());
    }

    @Test void arrivalWalkingAndRevisit() {
        values.publish(CrystalNucleus.MISSING).set("Amber, Topaz");
        var baseline = sample();
        assertSame(baseline, sample());
        assertTrue(values.get(CELL_VALUE).isEmpty());
        assertTrue(values.get(WALKED).isEmpty());
        for (int i = 1; i <= 11; i++) {
            feet = feet.add(20, 0, 0);
            var model = sample();
            if (i == 1) assertEquals("6,5", values.get(CELL_VALUE).orElseThrow());
            if (i == 3) assertEquals(4, model.walked().cardinality());
        }
        assertEquals(1L, values.get(WALKED).orElseThrow());
        lobby("mini34C");
        assertEquals(1, sample().walked().cardinality());
        assertTrue(values.get(CELL_VALUE).isEmpty());
        lobby("mini12B");
        assertEquals(12, sample().walked().cardinality());
        assertEquals(0, changes);
        game.accept(new Facts.Location("mini99", "SKYBLOCK", null, "hub", null));
        game.ticks(4);
        for (var key : List.of(CARD, CELL_VALUE, WALKED, ZONE, CRYSTAL, PERCENT, PINNED))
            assertTrue(values.get(key).isEmpty());
    }

    @Test void discoveryAndPlacement() {
        var missing = values.publish(CrystalNucleus.MISSING);
        missing.set("Amber");
        sample();
        assertEquals("Goblin Holdout", values.get(ZONE).orElseThrow());
        assertEquals(0, changes);
        HollowsBook.of(values).learn("m12B", HollowsPlace.GOBLIN_QUEENS_DEN,
                new Vec3(310, 100, 610), HollowsBook.Evidence.NPC, now);
        sample();
        sample();
        assertEquals(1, changes);
        assertTrue(values.get(ZONE).isEmpty());
        missing.set("Topaz");
        sample();
        missing.set("");
        sample();
        assertEquals(2, changes);
    }

    @Test void actualWidgetWakesForFirstMoveAndDiscoveryButNotRestore() {
        var widget = game.hud().widget(Id.of("mining.hollows_map"));
        sample();
        assertSame(Element.EMPTY, widget.content().apply(values));
        feet = feet.add(30, 0, 0);
        sample();
        assertTrue(widget.happening().test(values));
        assertNotSame(Element.EMPTY, widget.content().apply(values));
        now += 11_000;
        sample();
        assertFalse(widget.happening().test(values));
        lobby("mini34C");
        sample();
        assertSame(Element.EMPTY, widget.content().apply(values));
        HollowsBook.of(values).learn("m34C", HollowsPlace.ODAWA, feet, HollowsBook.Evidence.NPC, now);
        sample();
        assertTrue(widget.happening().test(values));
        lobby("mini12B");
        sample();
        lobby("mini34C");
        assertEquals(1, sample().pins().size());
        assertSame(Element.EMPTY, widget.content().apply(values));
    }

    @Test void compassEndsWhenPlaceKnownAndTeleportMarksOnlyDestination() {
        values.publish(WishingCompass.STATE).set("solved");
        values.publish(WishingCompass.X).set(600L);
        values.publish(WishingCompass.Z).set(400L);
        values.publish(WishingCompass.TARGET).set("Mines of Divan");
        assertEquals(HollowsGrid.index(600, 400), sample().compass());
        feet = new Vec3(790, 100, 780);
        assertEquals(2, sample().walked().cardinality());
        HollowsBook.of(values).learn("m12B", HollowsPlace.MINES_OF_DIVAN,
                new Vec3(600, 100, 400), HollowsBook.Evidence.COMPASS, now);
        assertEquals(-1, sample().compass());
    }

    @Test void reloadAndOptions() {
        assertEquals(HollowsZone.MITHRIL, sample().zones().get(16));
        settings.set(AreaWalls.LEARNED, "x|521|525");
        assertEquals(HollowsZone.JUNGLE, sample().zones().get(16));
        settings.set(SHOW, "always");
        settings.set(EXPLORED, false);
        feet = new Vec3(700, 40, 700);
        var lower = sample();
        assertEquals(HollowsZone.MAGMA, lower.here());
        assertTrue(lower.walked().isEmpty());
        assertTrue(values.get(PINNED).orElseThrow());
        assertEquals(1, HollowsBook.of(values).explored("m12B").count());
        feet = null;
        game.ticks(4);
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(values.get(PINNED).isEmpty());
    }

    @Test void lobbyIsSavedForTheNextStartOfTheGame() {
        sample();
        assertTrue(settings.get(HollowsBook.SAVED).startsWith("m12B|"));
        feet = new Vec3(700, 100, 700);
        sample();
        String before = settings.get(HollowsBook.SAVED);
        now += 10_000;
        sample();
        assertNotEquals(before, settings.get(HollowsBook.SAVED));
        var next = new HollowsBook();
        next.load(settings.get(HollowsBook.SAVED), now);
        assertEquals(2, next.explored("m12B").count());
    }

    @Test void turnsWithThePlayerWhenAsked() {
        assertEquals(HollowsMapModel.NORTH_UP, sample().turn());
        settings.set(ROTATE, true);
        // Yaw 0 looks south.
        assertEquals(12, sample().turn());
        assertTrue(HollowsMapCard.render(sample(), false).toString().contains("N↓"));
    }
}
