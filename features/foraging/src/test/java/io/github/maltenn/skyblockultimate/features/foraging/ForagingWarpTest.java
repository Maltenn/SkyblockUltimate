package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Changes island and comes back, the way the game does it: with a new connection. */
class ForagingWarpTest {
    private static final String ONE = "00000000-0000-0000-0000-000000000001";
    private static final String TWO = "00000000-0000-0000-0000-000000000002";
    private static final String FUSED = "FUSION! You obtained a Bolt Shard!";

    private Instant now = Instant.parse("2026-12-16T12:00:00Z");
    private ReplayHarness game;
    private Values values;

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        game.warp("mini1", "foraging_3", "Apple", ONE);
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false, List.of())); }

    private void tab(String... rows) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, Stream.concat(
                Stream.of("               Info", "Area: Hub", " Server: mini1"), Stream.of(rows))
                .map(GameText::of).toList()));
    }

    private void toggle(String feature) {
        var enabled = Setting.toggle(feature + ".enabled", true);
        game.kernel().settings().set(enabled, false);
        game.kernel().features().refresh();
        game.kernel().settings().set(enabled, true);
        game.kernel().features().refresh();
    }

    @Test void anthillsOfTheSessionSurviveAWarp() {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        chat("You destroyed an anthill, angering the ants inside!");
        assertEquals(1L, values.get(QueenAnt.ANTHILLS).orElseThrow());
        game.warp("mini2", "foraging_3", "Apple", ONE);
        assertEquals(1L, values.get(QueenAnt.ANTHILLS).orElseThrow());
        game.warp("mini3", "foraging_3", "Pear", TWO);
        assertEquals(0L, values.get(QueenAnt.ANTHILLS).orElseThrow());
    }

    @Test void affordableUpgradeIsNotRepeatedAfterAWarp() {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("foraging.hotf_upgrade_affordable"), events::add);
        game.accept(new Facts.MenuOpened(1, GameText.of("Heart of the Forest"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(1, "minecraft:stone", null, 1,
                GameText.of("Sweep"), List.of(GameText.of("Level 12/50"))))));
        tab("Forest Whispers: 48,210");
        assertEquals(1, events.size());
        game.warp("mini2", "hub", "Apple", ONE);
        tab("Forest Whispers: 48,210");
        assertEquals(1, events.size());
        tab("Forest Whispers: 2");
        tab("Forest Whispers: 48,210");
        assertEquals(2, events.size(), "spent and saved up again");
    }

    @Test void fusionSessionSurvivesAWarp() {
        game.accept(new Facts.MenuOpened(1, GameText.of("Confirm Fusion"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(7, "minecraft:player_head", null, 1,
                GameText.of("Cinderbat"), List.of(GameText.of("Required to fuse: 5"))))));
        chat(FUSED);
        long before = values.get(Fusion.UNPRICED_SESSION).orElseThrow().longValue();
        assertEquals(1, before);
        game.warp("mini2", "hub", "Apple", ONE);
        assertEquals(1, values.get(Fusion.UNPRICED_SESSION).orElseThrow().longValue());
        game.warp("mini3", "hub", "Pear", TWO);
        assertEquals(0, values.get(Fusion.UNPRICED_SESSION).map(Number::longValue).orElse(0L));
        game.warp("mini4", "hub", "Apple", ONE);
        assertEquals(1, values.get(Fusion.UNPRICED_SESSION).orElseThrow().longValue());
        toggle("foraging.fusion");
        assertEquals(0, values.get(Fusion.UNPRICED_SESSION).map(Number::longValue).orElse(0L));
    }
}
