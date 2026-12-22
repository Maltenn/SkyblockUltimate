package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.Raffle.*;
import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.stream.IntStream;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class RaffleTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private final List<Map<String, Object>> tasks = new ArrayList<>();
    private final List<Map<String, Object>> reveals = new ArrayList<>();

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, new GeneratedModule().modules().stream()
                .map(m -> new ModuleDescriptor(m.id(), m.dependsOn(), m.features().stream()
                        .filter(f -> f.id().value().equals("everyday.raffle")).toList()))
                .toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        values = game.session().values();
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        travel("hub");
        game.services().triggers().listen(Id.of("everyday.raffle_task_done"), tasks::add);
        game.services().triggers().listen(Id.of("everyday.raffle_prize_revealed"), reveals::add);
    }

    @AfterEach void healthy() {
        assertEquals(List.of(), game.errors());
        assertTrue(game.alerts().isEmpty());
    }

    private void travel(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    private static SlotItem item(int index, String name, String state) {
        return new SlotItem(index, "minecraft:book", null, 1, GameText.of(name), List.of(GameText.of(state)));
    }

    private void open(String title) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
    }

    private void tasks(int left) {
        open("Raffle Tasks");
        game.accept(new Facts.MenuContents(1, IntStream.rangeClosed(1, 21)
                .mapToObj(i -> item(i + 9, "Task " + i, i <= left ? "INCOMPLETE" : "COMPLETE")).toList()));
    }

    private void prizes(boolean waiting) {
        game.accept(new Facts.MenuContents(1, List.of(
                item(10, "First", waiting ? "Click to reveal your prize!" : "You claimed your prize!"),
                item(11, "Second", "You claimed your prize!"),
                item(12, "Third", "You've claimed this raffle!"))));
    }

    private Menu menu() {
        return game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    private long tints() {
        var menu = menu();
        return menu.items().stream().filter(item ->
                game.services().slotOverlays().menuSlotDecoration(item, menu).isPresent()).count();
    }

    private String panel() {
        var panels = game.services().menuPanels();
        var layout = new ElementLayout(new FixedWidthMeasurer());
        if (panels.update(new MenuContents(Optional.of(menu()), List.of()), Themes.MODERN, layout).height() == 0)
            return "";
        var canvas = new TextCanvas(120, 80);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    private void noViews() {
        assertFalse(game.services().slotOverlays().hasMenuSlotProviders());
        assertTrue(game.services().menuPanels().isEmpty());
    }

    private void noCounts() {
        assertTrue(values.get(LEFT).isEmpty());
        assertTrue(values.get(COMPLETED).isEmpty());
        assertTrue(values.get(WAITING).isEmpty());
    }

    @Test void countsRefreshAndReopen() {
        tasks(3);
        assertEquals(3, tints());
        assertTrue(panel().contains("3 left of 21"), this::panel);
        assertEquals(3L, values.get(LEFT).orElseThrow());
        assertEquals(18L, values.get(COMPLETED).orElseThrow());
        assertTrue(tasks.isEmpty());
        game.accept(new Facts.MenuClosed(1));
        noViews();
        open("Previous Raffles");
        noViews();
        prizes(true);
        assertEquals(1, tints());
        assertTrue(panel().contains("1 to reveal"), this::panel);
        assertEquals(1L, values.get(WAITING).orElseThrow());
        assertEquals(3L, values.get(LEFT).orElseThrow());
        assertTrue(reveals.isEmpty());
        prizes(false);
        prizes(false);
        assertEquals(List.of(Map.of("raffle", "First")), reveals);
        assertEquals("", panel());
        assertEquals(0, tints());
        assertTrue(values.get(WAITING).isEmpty());
        tasks(2);
        assertEquals(List.of(Map.of("task", "Task 3")), tasks);
        assertEquals(2, tints());
    }

    @Test void contextAndProfileBoundaries() {
        tasks(3);
        open("Previous Raffles");
        prizes(true);
        travel("dynamic");
        assertEquals(3L, values.get(LEFT).orElseThrow());
        assertEquals(18L, values.get(COMPLETED).orElseThrow());
        assertEquals(1L, values.get(WAITING).orElseThrow());
        tasks(2);
        assertEquals(2L, values.get(LEFT).orElseThrow());
        assertEquals(19L, values.get(COMPLETED).orElseThrow());
        assertTrue(tasks.isEmpty());
        game.accept(new Facts.Chat(GameText.of("Profile ID: 12345678-1234-1234-1234-123456789ab1"), false));
        noCounts();
        tasks(0);
        assertEquals("", panel());
        assertTrue(values.get(LEFT).isEmpty());
        assertEquals(21L, values.get(COMPLETED).orElseThrow());
        assertTrue(tasks.isEmpty());
        assertTrue(reveals.isEmpty());
    }

    @Test void sameIslandServerTransferResetsPrizeBaseline() {
        open("Previous Raffles");
        prizes(true);
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        assertEquals(1L, values.get(WAITING).orElseThrow());
        open("Previous Raffles");
        prizes(false);
        assertTrue(values.get(WAITING).isEmpty());
        assertTrue(reveals.isEmpty());
    }

    @Test void settingsAndLifecycle() {
        tasks(3);
        settings.set(DONE, true);
        assertEquals(21, tints());
        settings.set(TASKS, false);
        assertEquals(18, tints());
        settings.set(PANEL, false);
        assertEquals("", panel());
        open("SkyBlock Menu");
        prizes(true);
        noViews();
        assertEquals(0, tints());
        open("Previous Raffles");
        prizes(true);
        settings.set(PRIZES, false);
        assertEquals(2, tints());
        settings.set(PANEL, true);
        assertTrue(panel().contains("1 to reveal"));
        var enabled = Setting.toggle("everyday.raffle.enabled", true);
        settings.set(enabled, false);
        game.kernel().features().refresh();
        noCounts();
        noViews();
        assertEquals(0, tints());
        assertEquals("", panel());
        prizes(false);
        settings.set(enabled, true);
        game.kernel().features().refresh();
        assertEquals(3, tints());
        assertTrue(reveals.isEmpty());
        assertTrue(tasks.isEmpty());
    }
}
