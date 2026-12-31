package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.stream.Stream;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

/** The real roster, boss room and entity reads together. */
class LeapCountTest {
    private static final ValueKey<String> LINE = ValueKey.of("sbu.alert.line", String.class);
    private long now;
    private ReplayHarness game;
    private Values values;
    private double me;
    private final Map<String, Double> mates = new LinkedHashMap<>();
    private final List<Map<String, Object>> all = new ArrayList<>();

    @BeforeEach void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> Set.of(Id.of("dungeons.leap_count"), Id.of("dungeons.teammates")).contains(f.id())).toList())).showNotices();
        values = game.kernel().services().get(Values.class);
        game.services().triggers().listen(Id.of("dungeon.all_leaped"), all::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "dungeon", null));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, Stream.of("         Party (3)", "[MVP+] Alex (Mage L)",
                "[VIP] Me (Archer XL)", "[VIP] Sam (Healer XL)").map(GameText::of).toList()));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), Stream.of("The Catacombs (F7)", "Time Elapsed: 5m",
                "[M] Alex 1,234❤", "[H] Sam 1,234❤").map(GameText::of).toList()));
        mates.put("Alex", 60.0);
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }
    private Optional<Long> here() { return values.get(LeapCount.HERE); }

    private void reads(int count) {
        for (int i = 0; i < count; i++) {
            now += 200;
            var rows = new ArrayList<SeenEntity>();
            int id = 1;
            for (var mate : mates.entrySet()) {
                rows.add(new SeenEntity(id, SeenEntity.BODY, "minecraft:player", mate.getValue(), 64, 0, .6, 1.8, "real", null));
                rows.add(new SeenEntity(id, SeenEntity.PLAYER_PROFILE, mate.getKey(), mate.getValue(), 64, 0, .6, 1.8,
                        "00000000-0000-4000-8000-00000000000" + id, null));
                id++;
            }
            game.accept(new Facts.Entities("Me", me, 64, 0, rows));
        }
    }

    @Test void countsWhoComes() {
        reads(1);
        assertFalse(game.session().mobs().wanted() && here().isPresent());
        chat("[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!");
        reads(10);
        assertEquals(Optional.empty(), here());
        mates.put("Alex", 1.0);
        reads(1);
        assertEquals(Optional.of(1L), here());
        assertTrue(all.isEmpty());
        // Out of sight before, beside you now.
        mates.put("Sam", 2.0);
        reads(2);
        assertEquals(Optional.of(2L), here());
        assertEquals(List.of(Map.of("players", 2L)), all);
        assertEquals("All 2 are here", values.get(LINE).orElseThrow());
        reads(20);
        assertEquals(Optional.empty(), here(), "gone once read");
        assertEquals(1, all.size());
        chat(" ☠ Defeated Necron in 6m 23s");
        mates.put("Alex", 60.0);
        reads(10);
        mates.put("Alex", 1.0);
        reads(2);
        assertEquals(Optional.empty(), here(), "the fight is over");
    }

    @Test void walkingUpOrLeapingYourselfIsNoArrival() {
        chat("[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!");
        mates.put("Alex", 20.0);
        reads(10);
        for (double x = 20; x >= 1; x -= 3) {
            mates.put("Alex", x);
            reads(1);
        }
        assertEquals(Optional.empty(), here());
        me = 100;
        mates.put("Sam", 101.0);
        reads(20);
        assertEquals(Optional.empty(), here());
    }

    @Test void theDeadAreNotWaitedFor() {
        chat("[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!");
        reads(10);
        mates.put("Alex", 1.0);
        reads(1);
        assertTrue(all.isEmpty());
        chat(" ☠ Sam was killed by Maxor and became a ghost.");
        reads(1);
        assertEquals(1, all.size());
        assertEquals("Your teammate is here", values.get(LINE).orElseThrow());
    }
}
