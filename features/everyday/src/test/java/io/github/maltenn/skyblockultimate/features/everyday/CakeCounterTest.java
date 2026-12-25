package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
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

class CakeCounterTest {
    @TempDir Path folder;
    private Instant now = Instant.parse("2026-12-24T12:00:00Z");
    private ReplayHarness game;
    private int server;
    private final List<Map<String, Object>> logged = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().triggers().listen(Id.of("collection.logged"), logged::add);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void go(String mode, String title) {
        game.warp("mini" + ++server, mode, "Apple", "12345678-1234-1234-1234-123456789012");
        game.accept(new Facts.Scoreboard(GameText.of(title), List.of()));
        game.ticks(5);
    }

    private void see(String... lines) {
        var tags = new ArrayList<SeenEntity>();
        for (int i = 0; i < lines.length; i++) {
            tags.add(new SeenEntity(i + 1, SeenEntity.NAME_TAG, lines[i], 4.5, 66 - i * .25, 7.5, .5, 1));
        }
        game.accept(new Facts.Entities("Me", 0, 64, 0, tags));
        game.ticks(100);
    }

    private List<String> told() {
        return game.said().stream().filter(s -> s.startsWith("everyday.cake_counter ")).toList();
    }

    @Test
    void oneLineAfterATripWithTheGain() {
        go("dynamic", "SKYBLOCK");
        assertTrue(game.session().mobs().wanted());
        see("Cakes Eaten: 9,453,416", "Souls Found: 9,341");
        assertEquals(List.of(), told(), "the first reading is only remembered");
        now = now.plusSeconds(600);
        go("hub", "SKYBLOCK");
        go("dynamic", "SKYBLOCK");
        see("Cakes Eaten: 9,453,516", "Souls Found: 9,341");
        assertEquals(List.of(), told(), "a short trip adds to the next line");
        go("hub", "SKYBLOCK");
        now = now.plusSeconds(3 * 86400 - 600);
        go("dynamic", "SKYBLOCK");
        see("Cakes Eaten: 9,456,416", "Souls Found: 9,343");
        assertEquals(1, told().size());
        assertTrue(told().getFirst().endsWith("Cake Counter: +3,000 cakes, +2 souls in 3d · 1k a day"), told().toString());
    }

    @Test
    void guestIslandsAreNotRead() {
        go("dynamic", "SKYBLOCK GUEST");
        see("Cakes Eaten: 5", "Souls Found: 1");
        assertTrue(game.services().trackers().tracker(Id.of("everyday.cake_counter")).label("counts").isEmpty());
    }

    @Test
    void aSoulIsPointedOutAndLogged() {
        go("hub", "SKYBLOCK");
        game.accept(new Facts.Chat(GameText.of("You found a Cake Soul!"), false));
        assertEquals(1, told().size());
        assertEquals("Cake Soul", logged.getFirst().get("item"));
    }

    @Test
    void countersAreComparedByPlace() {
        var before = CakeTally.load("cakes,1,2,3 100 0;cakes,9,2,3 5000 0;souls,1,1,3 4 0;broken;x y z");
        var after = CakeTally.load("cakes,1,2,3 150 50;cakes,4,4,4 9000 50;souls,1,1,3 4 50");
        assertEquals(new CakeTally.Gain(50, 0, 50), after.since(before).orElseThrow());
        var same = CakeTally.load("cakes,1,2,3 6000 50;cakes,9,2,3 6000 50");
        assertEquals(5900, same.since(before).orElseThrow().cakes(), "one total on two counters counts once");
        assertTrue(CakeTally.load("cakes,1,2,3 90 50").since(before).isEmpty());
    }
}
