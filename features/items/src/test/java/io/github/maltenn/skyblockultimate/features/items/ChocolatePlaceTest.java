package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.FactoryRankTest.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChocolatePlaceTest {
    private static final String ONE = "00000000-0000-0000-0000-000000000001";
    private static final String TWO = "00000000-0000-0000-0000-000000000002";
    private Instant now = Instant.ofEpochSecond(1_800_000_000L);
    private ReplayHarness game;

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().iterator().next();
        var features = module.features().stream().filter(f -> f.id().value().equals("items.chocolate_factory")).toList();
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(), features));
        game.kernel().settings().set(ChocolateFactory.PLACE_CHANGE, true);
        game.warp("mini1", "hub", "Apple", ONE);
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void look(String line) {
        var menu = menu(production(), bro(14, 1200), item(9, "100 Chocolate", "400 per second"),
                item(51, "Chocolate Leaderboard", line));
        game.kernel().events().post(new MenuChanged(Optional.of(menu), Optional.<Menu>empty()));
        game.kernel().events().post(new MenuChanged(Optional.<Menu>empty(), Optional.of(menu)));
    }

    private List<String> said() {
        return game.said().stream().filter(line -> line.contains("Chocolate place")).toList();
    }

    private void later(long seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(1);
    }

    @Test void aChangeIsToldOnceAnHourAgainstTheLastLine() {
        look("You are #5,139 in all-time Chocolate.");
        assertEquals(5139L, game.session().values().get(ChocolateFactory.PLACE).orElseThrow());
        later(600);
        look("You are #5,130 in all-time Chocolate.");
        assertEquals(List.of(), said(), "too soon");
        game.warp("mini2", "garden", "Apple", ONE);
        later(6_600);
        look("You are #5,127 in all-time");
        look("You are #5,127 in all-time");
        assertEquals(1, said().size());
        assertTrue(said().getFirst().contains("#5,127 \u00B7 up 12 in 2h 0m"), said().toString());
        later(4_000);
        look("You are #5,128");
        assertTrue(said().getLast().contains("down 1 in"), said().toString());
    }

    @Test void anotherProfileHasItsOwnPlace() {
        look("You are #5,139");
        later(7_200);
        game.warp("mini2", "hub", "Banana", TWO);
        assertTrue(game.session().values().get(ChocolateFactory.PLACE).isEmpty());
        look("You are #90");
        assertEquals(List.of(), said());
        later(-20_000);
        look("You are #80");
        assertEquals(List.of(), said(), "a clock set back starts over");
    }
}
