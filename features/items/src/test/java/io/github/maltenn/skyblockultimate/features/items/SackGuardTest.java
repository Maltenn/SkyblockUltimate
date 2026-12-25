package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Press;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SackGuardTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("items.sack_guard.enabled", false);
    private final SkyblockItem sack = item("LARGE_MINING_SACK", "Right Click to open!");
    private ReplayHarness game;

    @BeforeEach
    void start(@TempDir Path folder) {
        // Alone: other guards hold back crafts and drops of the same item for their own reasons.
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, InstantSource.fixed(Instant.EPOCH), new ModuleDescriptor(module.id(),
                module.dependsOn(), module.features().stream()
                        .filter(feature -> feature.id().value().equals("items.sack_guard")).toList()));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", "Hub"));
        turn(true);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void turn(boolean on) {
        game.kernel().settings().set(ENABLED, on);
        game.kernel().features().refresh();
    }

    private static SkyblockItem item(String id, String line) {
        return ItemReader.read(Map.of("id", id), "Large Mining Sack", List.of("Item sack", "", line), 1).orElseThrow();
    }

    private void open(String title) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of()));
    }

    private Optional<String> click(SkyblockItem item, Action action, Press press) {
        return game.services().itemGuard().check(item, action, ItemGuard.NO_SLOT, press);
    }

    @Test
    void secondLeftClickGoesThrough() {
        open("Sack of Sacks");
        assertTrue(click(sack, Action.MENU, Press.LEFT).isPresent());
        assertTrue(click(sack, Action.MENU, Press.LEFT).isEmpty());
        assertTrue(click(sack, Action.MENU, Press.LEFT).isPresent());
    }

    @Test
    void everythingElseIsFree() {
        assertTrue(click(sack, Action.MENU, Press.LEFT).isEmpty(), "no menu");
        open("Large Mining Sack");
        assertTrue(click(sack, Action.MENU, Press.LEFT).isEmpty(), "inside a sack");
        open("Sack of Sacks");
        for (var press : Press.values())
            if (press != Press.LEFT) assertTrue(click(sack, Action.MENU, press).isEmpty(), press.name());
        for (var action : Action.values())
            if (action != Action.MENU) assertTrue(click(sack, action, Press.LEFT).isEmpty(), action.name());
        assertTrue(click(item("LARGE_MINING_SACK", "Click to craft!"), Action.MENU, Press.LEFT).isEmpty());
        assertTrue(click(item("COAL", "Right Click to open!"), Action.MENU, Press.LEFT).isEmpty());
        turn(false);
        assertTrue(click(sack, Action.MENU, Press.LEFT).isEmpty(), "off");
    }

    @Test
    void warpKeepsIt() {
        open("Sack of Sacks");
        game.accept(new Facts.MenuClosed(1));
        game.warp("mini2A", "garden", "Garden", "00000000-0000-0000-0000-000000000001");
        assertTrue(click(sack, Action.MENU, Press.LEFT).isEmpty());
        open("Sack of Sacks");
        assertTrue(click(sack, Action.MENU, Press.LEFT).isPresent());
    }
}
