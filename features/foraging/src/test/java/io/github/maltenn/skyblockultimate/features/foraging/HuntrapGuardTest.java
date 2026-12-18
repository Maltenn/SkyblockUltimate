package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.domain.menu.GuardMenus;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HuntrapGuardTest {
    private ReplayHarness game;
    private final List<Map<String, Object>> stopped = new ArrayList<>();
    private final List<Map<String, Object>> confirmed = new ArrayList<>();
    private final SkyblockItem small = item("RETIA_BASICA", "Small Huntrap", "Status: EMPTY");
    private final SkyblockItem icon = GuardMenus.iconItem(
            new GuardMenus.Icon("Astral Huntrap", List.of("Status: EMPTY")), 1);

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, InstantSource.fixed(Instant.EPOCH),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "galatea", "Galatea"));
        game.services().triggers().listen(HuntrapGuard.STOPPED, stopped::add);
        game.services().triggers().listen(HuntrapGuard.CONFIRMED, confirmed::add);
    }

    @AfterEach void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private static SkyblockItem item(String id, String name, String status) {
        return ItemReader.read(Map.of("id", id), name, List.of(status), 1).orElseThrow();
    }

    private void open(String title) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 27));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(10, "minecraft:paper", null, 1,
                GameText.of(small.name()), List.of(GameText.of("Status: EMPTY"))))));
    }

    private Optional<String> click(SkyblockItem item) {
        return game.services().itemGuard().check(item, Action.MENU);
    }

    @Test void stopsEmptyTrap() {
        open("Hunting Toolkit");
        var values = game.session().values();
        assertEquals(Optional.of(0L), values.get(HuntrapGuard.BLOCKED));
        assertTrue(values.get(HuntrapGuard.LAST).isEmpty());
        assertEquals(Optional.of("empty trap"), click(small));
        assertEquals(Optional.of(1L), values.get(HuntrapGuard.BLOCKED));
        assertEquals(Optional.of(small.name()), values.get(HuntrapGuard.LAST));
        assertEquals(List.of(Map.of("trap", small.name(), "id", small.id(), "tier", "small", "count", 1L)), stopped);
    }

    @Test void confirmsOnceThenStopsAgain() {
        open("Hunting Toolkit");
        assertTrue(click(small).isPresent());
        assertTrue(click(small).isEmpty());
        assertEquals(Optional.of(1L), game.session().values().get(HuntrapGuard.BLOCKED));
        assertTrue(click(small).isPresent());
        assertEquals(List.of(Map.of("trap", small.name(), "id", small.id(), "tier", "small")), confirmed);
    }

    @Test void plainIcon() {
        open("Hunting Toolkit");
        assertEquals("SBU_MENU_ICON", icon.id());
        assertTrue(click(icon).isPresent());
        assertEquals(List.of(Map.of("trap", icon.name(), "id", "", "tier", "", "count", 1L)), stopped);
    }

    @Test void ignoresOtherMenusStatusesAndActions() {
        assertTrue(click(small).isEmpty());
        for (String title : List.of("Hunting Box", "Chest")) {
            open(title);
            assertTrue(click(small).isEmpty());
        }
        open("Hunting Toolkit");
        assertTrue(click(item(small.id(), small.name(), "Status: ACTIVE")).isEmpty());
        for (Action action : Action.values()) {
            if (action != Action.MENU) assertTrue(game.services().itemGuard().check(small, action).isEmpty());
        }
        assertTrue(stopped.isEmpty());
    }

    @Test void allowsIdsAndNames() {
        open("Hunting Toolkit");
        game.kernel().settings().set(HuntrapGuard.ALLOW, "RETIA_BASICA");
        assertTrue(click(small).isEmpty());
        assertTrue(click(item("RETIA_SUPREMA", icon.name(), "Status: EMPTY")).isPresent());
        game.kernel().settings().set(HuntrapGuard.ALLOW, "astral huntrap");
        assertTrue(click(icon).isEmpty());
        assertTrue(click(small).isPresent());
    }

    @Test void disabled() {
        open("Hunting Toolkit");
        game.kernel().settings().set(Setting.toggle("foraging.huntrap_guard.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(click(small).isEmpty());
        assertTrue(stopped.isEmpty());
    }
}
