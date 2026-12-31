package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.QuiverHistory;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AlphaSeparationTest {
    private static final String ID = "691d6a3b-23ea-4541-80b5-771facc73b16";
    private ReplayHarness game;

    @BeforeEach void start(@TempDir Path folder) {
        AlphaNotice.resetForTests(); // not after a test: the harness warps once more then, and one launch says it once
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
    }

    @AfterEach void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void join(String environment) {
        game.accept(new Facts.Connection(false));
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello(environment));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        chat("You are playing on profile: Apple");
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private long blades() {
        var view = game.session().values().get(CollectionView.VIEW).orElseThrow();
        return view.tabs().stream().flatMap(t -> t.sources().stream()).filter(s -> s.id().equals("revenant"))
                .flatMap(s -> s.items().stream()).filter(i -> i.name().equals("Scythe Blade"))
                .findFirst().orElseThrow().count();
    }

    private void drop(int count) {
        game.services().triggers().fire(Id.of("drop.rare"), Map.of("item", "Scythe Blade", "count", count));
        assertEquals(count, blades());
    }

    @Test void sameIdResumesIndependentCollectionLogsAndEarlyDrops() {
        game.forgetProfiles(true); // what comes before an id nobody knows yet
        join("PRODUCTION");
        chat("Profile ID: " + ID);
        drop(2);
        join("BETA");
        assertEquals(0, blades());
        drop(3);
        chat("Profile ID: " + ID);
        assertEquals(0, blades());
        drop(5);
        join("PRODUCTION");
        chat("Profile ID: " + ID);
        assertEquals(2, blades());
        join("BETA");
        assertEquals(3, blades());
        chat("Profile ID: " + ID);
        assertEquals(5, blades());
    }

    @Test void sidebarCorrectionReplacesTheNameFallbackBeforeId() {
        var history = game.kernel().services().get(QuiverHistory.class);
        var main = new QuiverHistory.Snapshot("Flint Arrow", Map.of("Flint Arrow", 100L));
        history.remember("Apple", main);
        join("PRODUCTION");
        assertEquals(100L, game.session().values().get(Quiver.ARROWS).orElseThrow());
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(new GameText("alpha.hypixel.net", "\u00a7ealpha.hypixel.net"))));
        assertTrue(game.session().values().get(Quiver.TYPE).isEmpty());
        chat("You set your selected arrow type to Flint Arrow!");
        chat("You've added Flint Arrow x42 to your quiver!");
        assertEquals(42L, game.session().values().get(Quiver.ARROWS).orElseThrow());
        assertEquals(main, history.last("Apple").orElseThrow());
    }

    @Test void quiverUsesAlphaNameBeforeId() {
        join("BETA");
        var history = game.kernel().services().get(QuiverHistory.class);
        game.session().values().publish(SkyblockValues.QUIVER_ITEM).set(ItemReader.read(Map.of("id", "ARROW"),
                "Selector", List.of("Active Arrow: Flint Arrow (123)"), 1).orElseThrow());
        assertTrue(history.last("alpha-Apple").isPresent());
        assertTrue(history.last("Apple").isEmpty());
    }
}
