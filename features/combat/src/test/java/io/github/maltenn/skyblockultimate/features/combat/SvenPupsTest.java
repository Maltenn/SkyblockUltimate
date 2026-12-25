package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SvenPupsTest {
    private static final String DEAD = "Pups dead · hit the boss";
    private Instant now = Instant.parse("2026-12-23T12:00:00Z");
    private ReplayHarness game;
    private Values values;
    private List<String> lines;
    private final List<SeenEntity> seen = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        lines = Lines.of(game);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "foraging_1", null));
        quest("Sven Packmaster IV");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void quest(String boss) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), Stream.of("12/23/26 m1A", "Slayer Quest", boss,
                "Slay the boss!").map(GameText::of).toList()));
    }

    private void body(int id, double x, String... tags) {
        seen.add(new SeenEntity(id, SeenEntity.MOB, null, x, 64, 0, 0.6, 0.85));
        for (int i = 0; i < tags.length; i++) {
            seen.add(new SeenEntity(id + 1 + i, SeenEntity.NAME_TAG, tags[i], x, 65.5 - .3 * i, 0, 0.5, 1.975));
        }
    }

    private void boss(int id, double x, String owner) {
        body(id, x, "☠ Sven Packmaster 1M❤", "02:41", "Spawned by: " + owner);
    }

    private void read() {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.copyOf(seen)));
        seen.clear();
    }

    @Test
    void countsOwnPupsAndSaysOnceWhenTheyAreGone() {
        boss(10, 4, "Me");
        boss(20, 20, "Other");
        body(30, 5, "Alpha Chief Pup 50k/50k❤");
        body(40, 7, "Sven Pup 50k/50k❤");
        body(50, 19, "Alpha Chief Pup 50k/50k❤");
        read();
        assertEquals(2L, values.get(SvenPups.COUNT).orElseThrow());
        assertEquals(50L, values.get(SvenPups.RESISTANCE).orElseThrow());
        assertTrue(SlayerTracker.content(values).toString().contains("2 · boss resists 50%"));
        boss(10, 4, "Me");
        read();
        assertEquals(List.of(), lines);
        now = now.plusMillis(1_000);
        boss(10, 4, "Me");
        read();
        assertTrue(values.get(SvenPups.COUNT).isEmpty());
        assertFalse(SlayerTracker.content(values).toString().contains("Pups"));
        now = now.plusMillis(1_000);
        boss(10, 4, "Me");
        read();
        assertEquals(List.of(DEAD), lines);
    }

    @Test
    void silentWhenTheBossIsGoneTooAndWhenTurnedOff() {
        boss(10, 4, "Me");
        body(30, 5, "Sven Pup 50k/50k❤");
        read();
        now = now.plusSeconds(2);
        read();
        assertTrue(values.get(SvenPups.COUNT).isEmpty());
        game.kernel().services().get(Settings.class).set(SvenPups.ALERT, false);
        boss(10, 4, "Me");
        body(40, 5, "Sven Pup 50k/50k❤");
        read();
        now = now.plusSeconds(2);
        boss(10, 4, "Me");
        read();
        assertEquals(List.of(), lines);
    }

    @Test
    void aKilledBossThatStillLiesThereIsNoNews() {
        boss(10, 4, "Me");
        body(30, 5, "Sven Pup 50k/50k❤");
        read();
        for (int i = 0; i < 4; i++) {
            now = now.plusMillis(500);
            body(10, 4, "☠ Sven Packmaster 0❤", "02:41", "Spawned by: Me");
            read();
        }
        assertTrue(values.get(SvenPups.COUNT).isEmpty());
        assertEquals(List.of(), lines);
    }

    @Test
    void otherPlayersTierFiveAndAWarpShowNothing() {
        boss(20, 9, "Other");
        body(30, 10, "Sven Pup 50k/50k❤");
        read();
        assertTrue(values.get(SvenPups.COUNT).isEmpty());
        boss(10, 4, "Me");
        body(40, 5, "Sven Pup 50k/50k❤");
        read();
        assertEquals(1L, values.get(SvenPups.COUNT).orElseThrow());
        game.warp("mini2B", "hub", "Apple", "691d6a3b-23ea-4541-80b5-771facc73b16");
        assertTrue(values.get(SvenPups.COUNT).isEmpty());
        quest("Packmaster Soul V");
        boss(10, 4, "Me");
        body(60, 5, "Alpha Chief Pup 50k/50k❤");
        read();
        assertTrue(values.get(SvenPups.COUNT).isEmpty());
        assertEquals(List.of(), lines);
    }
}
