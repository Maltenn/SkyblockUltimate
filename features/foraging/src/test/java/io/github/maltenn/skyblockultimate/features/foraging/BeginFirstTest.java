package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.Activity;
import io.github.maltenn.skyblockultimate.api.skyblock.Doing;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

/** Marks and ways that take the player along places wait until the player begins with them, or says so. */
class BeginFirstTest {
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";
    private long now = 1_000_000;
    private ReplayHarness game;
    private Doing doing;
    private Doing.Handle handle;
    private final FakeSurvey sight = new FakeSurvey();

    @BeforeEach void start(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                m.features().stream().filter(f -> f.id().equals(Id.of("foraging.honeyhive"))).toList()));
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), modules.toArray(ModuleDescriptor[]::new));
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(new Vec3(0, 64, 0)); }
            @Override public Optional<Look> look() { return Optional.of(new Look(0, 0)); }
        });
        game.services().setVisibleBlocks(sight);
        doing = game.kernel().services().get(Doing.class);
        // As the feature "What you are doing" does while it is on.
        handle = doing.follow();
        game.warp("mini1", "foraging_3", "Apple", PROFILE);
        handle.arrived("torrhus_canyon");
        sight.see(Honeyhives.NEST, "minecraft:air", 5, new Vec3(20, 64, 0), new Vec3(40, 64, 0));
        ticks(3);
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void ticks(int seconds) {
        for (int i = 0; i < seconds; i++) {
            now += 1000;
            game.ticks(20);
        }
    }

    private List<Shape> marks() { return game.services().worldShapes().shapes(); }

    @Test void nothingIsShownOnArrival() { assertEquals(List.of(), marks()); }

    @Test void theFirstHiveStartsTheRound() {
        game.kernel().events().post(new BlockUsed(Honeyhives.NEST, new Vec3(20, 64, 0), now));
        game.accept(new Facts.Chat(GameText.of(HivePatterns.LOOT.examples().getFirst()), false));
        ticks(2);
        assertEquals(Optional.of(Activity.HIVES), doing.now());
        assertFalse(marks().isEmpty());
        doing.did(Activity.FISHING, Doing.SURE);
        ticks(2);
        assertEquals(List.of(), marks());
    }

    @Test void soDoesThePick() {
        doing.pick(Optional.of(Activity.HIVES));
        ticks(2);
        assertFalse(marks().isEmpty());
        doing.pick(Optional.empty());
        ticks(2);
        assertEquals(List.of(), marks());
    }

    @Test void theOldWayStaysAvailable() {
        handle.set(true, false);
        ticks(2);
        assertFalse(marks().isEmpty());
    }
}
