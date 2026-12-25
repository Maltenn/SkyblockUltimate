package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.garden.PhantomleafFieldTest.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.domain.menu.GuardMenus;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class GardenPuzzleReplayTest {
    private static final Id HUD = Id.of("garden.phantomleaf");
    private ReplayHarness game;
    private Values values;
    private int watches;
    private long now;
    private Vec3 feet;
    private final List<Map<String, Object>> solved = new ArrayList<>();
    private final List<Map<String, Object>> located = new ArrayList<>();
    private final List<Map<String, Object>> found = new ArrayList<>();

    @BeforeEach void setup(@TempDir Path folder) {
        var garden = new GeneratedModule().modules().iterator().next();
        var features = garden.features().stream().filter(f -> Set.of("garden.dna_analyzer", HUD.value())
                .contains(f.id().value())).toList();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new ModuleDescriptor(garden.id(), garden.dependsOn(), features));
        values = game.kernel().services().get(Values.class);
        game.services().triggers().listen(DnaAnalyzer.SOLVED, solved::add);
        game.services().triggers().listen(Phantomleaf.LOCATED, located::add);
        game.services().triggers().listen(Phantomleaf.FOUND, found::add);
        game.services().setSounds(new Sounds() {
            public boolean available() { return true; }
            public Subscription watch(Set<String> ids) {
                assertEquals(Set.of(PhantomleafHunt.DRUM), ids);
                watches++;
                return () -> watches--;
            }
        });
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
    }

    @AfterEach void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(game.alerts().isEmpty());
    }

    private void island(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    private void open(String name) { game.accept(new Facts.MenuOpened(1, GameText.of(name), 54)); }

    private void board(int remaining) {
        var slots = new ArrayList<SlotItem>();
        for (int i = 9; i < 45; i++) {
            int col = i % 9;
            String colors = col % 2 == 1 && col <= 5 && col >= 7 - 2 * remaining ? "ae9c" : "ce9a";
            var name = new GameText("DNA", "\u00a7" + colors.charAt(i / 9 - 1) + "DNA");
            slots.add(new SlotItem(i, "minecraft:paper", null, 1, name, List.of()));
        }
        slots.add(new SlotItem(49, "minecraft:barrier", null, 1, GameText.of("Close"), List.of()));
        game.accept(new Facts.MenuContents(1, slots));
    }

    private boolean marked(int slot) {
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu)
                .filter(mark -> mark.highlight().isPresent()).isPresent();
    }

    @Test void countdown() {
        for (String mode : List.of("hub", "farming_1")) {
            island(mode);
            open("Phantomleaf DNA");
            for (int n = 3; n >= 0; n--) {
                board(n);
                assertEquals((long) n, values.get(DnaAnalyzer.LEFT).orElseThrow());
                assertFalse(game.services().menuPanels().isEmpty());
                var shown = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
                assertTrue(game.services().tooltips().hideMenuTooltip(shown, 9, "paper"));
                assertFalse(game.services().tooltips().hideMenuTooltip(shown, 49, "barrier"));
                if (n > 0) {
                    assertTrue(marked(16 - 2 * n));
                    assertTrue(marked(43 - 2 * n));
                }
            }
            board(0);
            assertFalse(marked(14));
            assertEquals(List.of(Map.of("swaps", 3L)), solved);
            solved.clear();
            game.accept(new Facts.MenuClosed(1));
            assertTrue(values.get(DnaAnalyzer.LEFT).isEmpty());
            assertTrue(game.services().menuPanels().isEmpty());
        }
    }

    @Test void closeConfirmation() {
        island("hub");
        open("Phantomleaf DNA");
        board(3);
        var guard = game.services().itemGuard();
        var close = GuardMenus.iconItem(new GuardMenus.Icon("Close", List.of()), 1);
        assertTrue(guard.check(close, Action.MENU, 48).isEmpty());
        assertTrue(guard.check(close, Action.MENU, 49).isPresent());
        assertTrue(guard.check(close, Action.MENU, 49).isEmpty());
        assertEquals("Close the DNA Analyzer? Click again to close", guard.check(close, Action.MENU).orElseThrow());
        board(3);
        assertTrue(guard.check(close, Action.MENU).isEmpty());
        var settings = game.kernel().services().get(Settings.class);
        settings.set(DnaAnalyzer.GUARD_CLOSE, false);
        assertTrue(guard.check(close, Action.MENU).isEmpty());
        settings.set(DnaAnalyzer.GUARD_CLOSE, true);
        board(0);
        assertTrue(guard.check(close, Action.MENU).isEmpty());
    }

    @Test void quiet() {
        for (String mode : List.of("hub", "farming_1")) {
            island(mode);
            open("Phantomleaf DNA");
            board(0);
            game.accept(new Facts.MenuClosed(1));
            assertTrue(solved.isEmpty());
        }
        for (String title : List.of("Ultimate DNA Shard", "Chest")) {
            open(title);
            board(3);
            assertTrue(values.get(DnaAnalyzer.LEFT).isEmpty());
            assertTrue(game.services().menuPanels().isEmpty());
            assertFalse(marked(10));
        }
    }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }
    private void start() { chat("[CROP] Phantomleaf: Poof! Try and find me!"); }
    private void read(Vec3 p) {
        feet = p;
        // Drums repeat while the player stands still.
        for (int i = 0; i < 2; i++) {
            now += 100;
            game.kernel().events().post(drum(p, now));
        }
    }

    private Element card() { return game.hud().widget(HUD).content().apply(values); }

    @Test void hunt() {
        island("garden");
        read(A);
        assertEquals(0, watches);
        assertEquals(Element.EMPTY, card());
        start();
        assertEquals(1, watches);
        assertEquals(Element.EMPTY, card());
        read(A);
        assertNotEquals(Element.EMPTY, card());
        read(B);
        read(C);
        assertEquals("100,74,-41", values.get(Phantomleaf.SPOT).orElseThrow());
        assertEquals(1, located.size());
        assertEquals(2, game.services().worldShapes().shapes().size());
        chat("Phantomleaf: You found me!");
        chat("Phantomleaf: You found me!");
        assertEquals(1, found.size());
        assertEquals(Element.EMPTY, card());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertEquals(0, watches);
        start();
        chat("Phantomleaf: That's not me! Better luck next time!");
        assertEquals(0, watches);
        start();
        now += 120000;
        game.ticks(21);
        assertEquals(0, watches);
    }

    @Test void markLimitAndRestart() {
        island("garden");
        start();
        var settings = game.kernel().services().get(Settings.class);
        settings.set(Phantomleaf.MAX_MARKS, 1L);
        read(A);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertTrue(card().toString().contains("1+ spots"));
        read(B);
        read(C);
        settings.set(Phantomleaf.BEAM, false);
        assertEquals(1, game.services().worldShapes().shapes().size());
        feet = new Vec3(0.5, 74, 0.5);
        for (int i = 0; i < 2; i++) {
            now += 100;
            game.kernel().events().post(drum(A, now));
        }
        assertTrue(card().toString().contains("Starting over"));
        assertTrue(values.get(Phantomleaf.SPOT).isEmpty());
        now += 5000;
        assertFalse(card().toString().contains("Starting over"));
        read(A);
        read(B);
        read(C);
        assertEquals(1, located.size());
        settings.set(Phantomleaf.CARD, false);
        assertEquals(Element.EMPTY, card());
    }

    @Test void islands() {
        for (String mode : List.of("hub", "farming_1", "dynamic")) {
            island(mode);
            start();
            assertEquals(0, watches);
            assertFalse(game.hud().widgets().contains(HUD));
        }
        island("garden");
        start();
        read(A);
        island("hub");
        assertEquals(0, watches);
        island("garden");
        read(B);
        assertEquals(Element.EMPTY, card());
    }
}
