package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CommunityUpgradesTest {
    private static final String APPLE = "12345678-1234-1234-1234-123456789012";
    private static final String BANANA = "22345678-1234-1234-1234-123456789012";
    @TempDir Path folder;
    private Instant now = Instant.parse("2026-12-24T12:00:00Z");
    private ReplayHarness game;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "hub", "Apple", APPLE);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private static SlotItem upgrade(int slot, String name, String type, String length, String state) {
        return new SlotItem(slot, "minecraft:chest", null, 1, GameText.of(name),
                List.of(GameText.of("§8" + type + " Upgrade"), GameText.of("§8Duration: " + length), GameText.of(""),
                        GameText.of(state)));
    }

    private void shop(SlotItem... upgrades) {
        var items = new ArrayList<>(Arrays.asList(upgrades));
        items.add(new SlotItem(11, "minecraft:lime_stained_glass_pane", null, 1, GameText.of(" "), List.of()));
        game.accept(new Facts.MenuOpened(1, GameText.of("Community Shop"), 54));
        game.accept(new Facts.MenuContents(1, items));
    }

    private void close() {
        game.accept(new Facts.MenuClosed(1));
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(new GameText(line.replaceAll("§.", ""), line), false));
    }

    private void advance(long seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private Object value(String key) {
        return game.session().values().get(Id.of("upgrades." + key)).orElse(null);
    }

    private List<String> told() {
        return game.said().stream().filter(s -> s.startsWith("everyday.upgrades ")).toList();
    }

    private String panel() {
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        var panels = game.services().menuPanels();
        var layout = new ElementLayout(new FixedWidthMeasurer());
        if (panels.update(new MenuContents(menu, List.of()), Themes.MODERN, layout).height() == 0) return "";
        var canvas = new TextCanvas(160, 80);
        panels.drawList().replay(canvas);
        return canvas.toString().replace(" ", "").replace(".", "");
    }

    private void startMinions() {
        shop(upgrade(27, "Minion Slots III", "Profile", "1d", "§eClick to start upgrade!"),
                upgrade(36, "Gemstone Magic II", "Account", "4 days", "§eClick to start upgrade!"));
        assertTrue(panel().contains("ProfileFree"), panel());
        close();
        chat("§eYou started the §r§aMinion Slots III §r§eupgrade!");
    }

    @Test
    void saysOnceWhenReadyAndIsQuietAfterTheClaim() {
        startMinions();
        assertEquals("Minion Slots III", value("profile"));
        assertEquals(86400L, value("profile_seconds"));
        advance(86400 + 59);
        assertEquals(List.of(), told());
        advance(1);
        assertEquals(1, told().size());
        assertTrue(told().getFirst().contains("Minion Slots III ready to claim · Community Shop"));
        advance(600);
        game.warp("mini2", "combat_3", "Apple", APPLE);
        advance(600);
        assertEquals(1, told().size());
        chat("§eYou claimed the §r§aMinion Slots III §r§eupgrade!");
        assertNull(value("profile"));
    }

    @Test
    void aLaterLookAtTheShopDoesNotStartTheClockAgain() {
        startMinions();
        advance(80000);
        shop(upgrade(27, "Minion Slots III", "Profile", "1d", "§aCurrently upgrading!"));
        assertEquals(6400L, value("profile_seconds"));
        assertTrue(panel().contains("Profilein1h46m"), panel());
        shop(upgrade(27, "Minion Slots III", "Profile", "1d", "§cClick to claim!"));
        assertEquals(0L, value("profile_seconds"));
        assertTrue(panel().contains("ProfileReady"), panel());
        advance(100);
        assertEquals(List.of(), told(), "the player is looking at it");
        shop(upgrade(27, "Minion Slots IV", "Profile", "2d", "§eClick to start upgrade!"));
        assertNull(value("profile"));
    }

    @Test
    void waitsWhileBusyAndLeavesItToElizabeth() {
        startMinions();
        game.warp("mini3", "dungeon", "Apple", APPLE);
        advance(90000);
        assertEquals(List.of(), told());
        game.warp("mini4", "hub", "Apple", APPLE);
        advance(1);
        assertEquals(1, told().size());

        shop(upgrade(36, "Gemstone Magic II", "Account", "1h", "§aCurrently upgrading!"));
        close();
        advance(3600);
        chat("✆ Elizabeth ✆ ");
        advance(120);
        assertEquals(1, told().size());
    }

    @Test
    void accountUpgradesCountForEveryProfile() {
        shop(upgrade(27, "Minion Slots III", "Profile", "1d", "§aCurrently upgrading!"),
                upgrade(36, "Gemstone Magic II", "Account", "4d", "§aCurrently upgrading!"));
        close();
        game.warp("mini2", "hub", "Banana", BANANA);
        assertNull(value("profile"));
        assertEquals("Gemstone Magic II", value("account"));
        game.warp("mini3", "hub", "Apple", APPLE);
        assertEquals("Minion Slots III", value("profile"));
    }

    @Test
    void anUnreadLengthIsNeverCalledReady() {
        shop(upgrade(27, "Minion Slots III", "Profile", "a while", "§aCurrently upgrading!"));
        close();
        advance(1000);
        assertNull(value("profile"));
        assertEquals(List.of(), told());
    }

    @Test
    void savedForm() {
        var book = new UpgradeBook("Minion Slots III", Instant.ofEpochSecond(50), 2);
        assertEquals(Optional.of(book), UpgradeBook.load(book.save()));
        for (String bad : List.of("", "x 1 a", "5 x a", "5 1", "-5 1 a", "999999999999999 1 a")) {
            assertTrue(UpgradeBook.load(bad).isEmpty(), bad);
        }
    }
}
