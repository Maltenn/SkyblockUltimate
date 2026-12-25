package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ScrapFetchTest {
    private Instant now = Instant.ofEpochSecond(1_000_000);
    private ReplayHarness game;
    private ValuePublisher<SackStock> stock;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1A", MiningTab.DWARVEN_MINES, "Apple", "691d6a3b-23ea-4541-80b5-771facc73b16");
        stock = game.kernel().services().get(Values.class).publish(SackStock.STOCK);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void menu(String title, String item) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(31, "minecraft:lime_dye", null, 1,
                GameText.of(item), List.of()))));
    }

    private void carry(int scraps) {
        var stone = new SkyblockItem("STONE", Optional.empty(), "Stone", List.of(), 1, Optional.empty(), "",
                false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
        var scrap = new SkyblockItem("SUSPICIOUS_SCRAP", Optional.empty(), "Suspicious Scrap", List.of(), scraps, Optional.empty(), "",
                false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
        var items = scraps == 0 ? List.of(stone) : List.of(stone, scrap);
        game.services().setInventory(match -> items.stream().anyMatch(match));
    }

    private void sacks(long amount, boolean exact) {
        stock.set(new SackStock(List.of(new SackStock.Entry("Suspicious Scrap", Optional.of("SUSPICIOUS_SCRAP"), amount, exact, 1))));
    }

    private List<MenuButton> buttons() {
        return game.services().menuButtons().buttons(game.kernel().services().get(SkyblockState.class).menu());
    }

    @Test
    void fillsUpFromTheSacksBeforeADigOnly() {
        menu("Fossil Excavator", "Start Excavator");
        sacks(1_234, true);
        assertEquals(List.of(), buttons(), "the inventory is not known yet");
        carry(2);
        var button = buttons().getFirst();
        assertEquals("gfs SUSPICIOUS_SCRAP 62", button.command());
        assertEquals("Get 62 of 1.2k", button.label());
        assertEquals("side", game.services().menuButtons().layout());
        carry(3);
        assertEquals(List.of(), buttons());
        carry(0);
        sacks(5, false);
        assertEquals("gfs SUSPICIOUS_SCRAP 5", buttons().getFirst().command(), "no more than there is");
        menu("Fossil Excavator", "Dirt");
        assertEquals(List.of(), buttons(), "never during a dig");
        menu("Large Chest", "Start Excavator");
        assertEquals(List.of(), buttons());
        game.accept(new Facts.MenuClosed(1));
        assertEquals(List.of(), buttons());
    }

    @Test
    void oneClickTakesThemOnce() {
        menu("Fossil Excavator", "Start Excavator");
        sacks(500, true);
        carry(0);
        game.services().menuButtons().used(buttons().getFirst());
        assertEquals(List.of(), buttons(), "until they arrive");
        now = now.plusSeconds(6);
        assertEquals(1, buttons().size(), "they never came");
        // No inventory event reaches a feature while a menu is open: the count must be asked for.
        game.services().menuButtons().used(buttons().getFirst());
        carry(64);
        assertEquals(List.of(), buttons());
        now = now.plusSeconds(6);
        assertEquals(List.of(), buttons(), "never a second load while the first is carried");
        carry(0);
        assertEquals("gfs SUSPICIOUS_SCRAP 64", buttons().getFirst().command(), "used up in the same menu");
    }

    @Test
    void theBazaarOnlyWhenEmptyAndAllowed() {
        menu("Fossil Excavator", "Start Excavator");
        carry(0);
        assertEquals(List.of(), buttons(), "nobody looked into the sacks yet");
        sacks(0, false);
        assertEquals(List.of(), buttons());
        sacks(0, true);
        assertEquals("bz Suspicious Scrap", buttons().getFirst().command());
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK ♲"), List.of(GameText.of("♲ Ironman"),
                GameText.of("⏣ Dwarven Mines"))));
        assertEquals(List.of(), buttons(), "Ironman cannot buy");
    }
}
