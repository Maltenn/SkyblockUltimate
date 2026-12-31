package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.features.fishing.CreatureRoutes.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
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

class CreatureRoutesTest {
    private final List<Map<String, Object>> found = new ArrayList<>();
    private final List<Map<String, Object>> ready = new ArrayList<>();
    private final List<Map<String, Object>> soon = new ArrayList<>();
    private final List<String> lines = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private long now = 1_000_000;

    @BeforeEach
    void boot(@TempDir Path folder) {
        // Isolate the request count from other features which also need mobs.
        var module = new GeneratedModule().modules().getFirst();
        var only = module.features().stream().filter(f -> f.id().value().equals("fishing.creature_routes")).toList();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new ModuleDescriptor(module.id(), module.dependsOn(), only)).showNotices();
        values = game.session().values();
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        game.services().shareOffers().setKey("G");
        game.services().triggers().listen(FOUND, found::add);
        game.services().triggers().listen(AGAIN, ready::add);
        game.services().triggers().listen(SOON, soon::add);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void warp(String island) {
        game.warp("mini" + ++now + "A", island, "Apple", "00000000-0000-0000-0000-000000000001");
    }

    private void fish() {
        var bobber = values.publish(SkyblockValues.BOBBER_TENTHS);
        bobber.set(10L);
        bobber.clear();
        bobber.close();
    }

    private void nessie(String hp, double width) {
        game.accept(new Facts.Entities("Me", -650, 71, 12, List.of(
                new SeenEntity(1, SeenEntity.MOB, null, -663, 71, 12, width, 2),
                new SeenEntity(2, SeenEntity.NAME_TAG, "[Lv100] Nessie " + hp + "/2M❤", -663, 73.5, 12, .5, 2))));
    }

    private void flight() {
        fish();
        nessie("2M", 4);
        nessie("1M", 2);
    }

    private void catchFrog() {
        String line = SeaCreatureCatalog.byKey("puddle_jumper").orElseThrow().messages().getFirst();
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void tag(String text) {
        game.accept(new Facts.Entities("Me", 0, 71, 0,
                List.of(new SeenEntity(3, SeenEntity.NAME_TAG, text, 1, 72, 1, .5, 2))));
    }

    private void quiet() {
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertTrue(game.services().shareOffers().next().isEmpty());
        assertTrue(values.get(DESTINATION).isEmpty());
        assertTrue(values.get(SECONDS).isEmpty());
        assertTrue(values.get(HOPS).isEmpty());
        assertFalse(game.session().mobs().wanted());
    }

    @Test
    void destinationAndManualPartyShareOnce() {
        warp("foraging_2");
        flight();
        nessie("1M", 2);
        assertEquals(List.of(Map.of("destination", "Driptoad Delve")), found);
        assertEquals("Driptoad Delve", values.get(DESTINATION).orElseThrow());
        var label = assertInstanceOf(Shape.Label.class, game.services().worldShapes().shapes().getFirst());
        assertEquals(NessieRoute.DELVE.point().add(0, 2, 0), label.position());
        assertTrue(label.showDistance());
        assertFalse(label.throughWalls());
        assertTrue(game.alerts().contains("sound BELL"));
        var shares = game.services().shareOffers();
        assertTrue(shares.next().isPresent());
        assertTrue(game.alerts().stream().noneMatch(a -> a.startsWith("command ") || a.startsWith("chat ")));
        List<String> sent = new ArrayList<>();
        now += 1000;
        shares.press(true, sent::add);
        nessie("1M", 2);
        assertTrue(shares.next().isEmpty());
        assertEquals(List.of("pc Nessie is swimming to the Driptoad Delve"), sent);
        nessie("900k", 2);
        assertEquals(found, ready);
        assertTrue(lines.contains("Nessie can be hit again"));
        assertTrue(values.get(DESTINATION).isEmpty());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
    }

    @Test
    void fishingWindowAndWarpBaseline() {
        warp("foraging_2");
        quiet();
        fish();
        now += 299_999;
        game.ticks(4);
        assertTrue(game.session().mobs().wanted());
        now++;
        game.ticks(4);
        quiet();
        flight();
        assertTrue(game.services().shareOffers().next().isPresent());
        warp("hub");
        quiet();
        warp("foraging_2");
        quiet();
        fish();
        nessie("1M", 2);
        assertTrue(values.get(DESTINATION).isPresent());
        assertEquals(1, game.services().worldShapes().shapes().size());
        assertEquals(1, found.size());
        assertTrue(game.services().shareOffers().next().isEmpty());
    }

    @Test
    void optionalOutputs() {
        warp("galatea");
        var settings = game.kernel().settings();
        for (var toggle : List.of(SHARE, SOUND, READY, MARKER)) settings.set(toggle, false);
        flight();
        assertEquals(1, found.size());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertTrue(game.services().shareOffers().next().isEmpty());
        assertFalse(game.alerts().contains("sound BELL"));
        nessie("1M", 4);
        assertTrue(lines.isEmpty());
        assertEquals(1, ready.size());
        settings.set(NESSIE, false);
        flight();
        quiet();
    }

    @Test
    void islandAndMasterSwitch() {
        for (String island : List.of("hub", "foraging_1", "foraging_3")) {
            warp(island);
            flight();
            catchFrog();
            quiet();
        }
        game.kernel().settings().set(ENABLED, false);
        warp("foraging_2");
        flight();
        quiet();
        assertTrue(found.isEmpty());
    }

    @Test
    void visibleHopsAndWarpDuringRide() {
        warp("lotus_atoll");
        tag("RIBBIT");
        quiet();
        catchFrog();
        assertTrue(game.session().mobs().wanted());
        for (long i = 1; i <= 5; i++) {
            now += 5000;
            tag("RIBBIT");
            assertEquals(i, values.get(HOPS).orElseThrow());
            tag("COME AND GET ME!");
        }
        assertEquals(List.of(Map.of("seconds", 25L, "source", "landing")), soon);
        assertEquals(25L, values.get(SECONDS).orElseThrow());
        catchFrog();
        warp("foraging_2");
        now += 45_000;
        game.ticks(20);
        quiet();
        assertEquals(1, soon.size());
    }

    @Test
    void chatCanFinishOrWarnWithoutAnyVisibleTags() {
        warp("lotus_atoll");
        catchFrog();
        game.accept(new Facts.Chat(GameText.of("Wow! You’re a master jumper! Here’s a bonus; on me!"), false));
        quiet();
        assertTrue(soon.isEmpty());
        catchFrog();
        now += 29_000;
        game.accept(new Facts.Chat(GameText.of("Party > Wow! You caught me!"), false));
        assertTrue(soon.isEmpty());
        game.accept(new Facts.Chat(GameText.of("Wow! You caught me!"), false));
        assertEquals(List.of(Map.of("seconds", 29L, "source", "landing")), soon);
    }

    @Test
    void timerAndPuddleSwitch() {
        warp("lotus_atoll");
        var settings = game.kernel().settings();
        settings.set(PUDDLE, false);
        catchFrog();
        quiet();
        settings.set(PUDDLE, true);
        settings.set(SOUND, false);
        settings.set(DELAY, 30L);
        catchFrog();
        now += 30_000;
        game.ticks(4);
        assertEquals(List.of(Map.of("seconds", 30L, "source", "timer")), soon);
        assertFalse(game.alerts().contains("sound BELL"));
        now += 30_000;
        game.ticks(4);
        quiet();
    }
}
