package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.Values;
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
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChipsTest {
    private ReplayHarness game;
    private Settings settings;
    private Values values;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "garden", "Apple", "00000000-0000-0000-0000-000000000001");
        settings = game.kernel().settings();
        values = game.session().values();
        game.prices().bazaar("CROPSHOT_GARDEN_CHIP", 600_000, 500_000)
                .bazaar("VERMIN_VAPORIZER_GARDEN_CHIP", 1_000_000, 900_000);
        sowdust("1,000,000");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void sowdust(String amount) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Sowdust: " + amount))));
    }

    private static SlotItem chip(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:player_head", null, 1, GameText.of(name),
                Stream.of(lore).map(GameText::of).toList());
    }

    private void open(SlotItem... items) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Manage Chips"), 54));
        game.accept(new Facts.MenuContents(1, List.of(items)));
    }

    private String panel() {
        var panels = game.services().menuPanels();
        var size = panels.update(new MenuContents(menu(), List.of()), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        if (size.height() == 0) return "";
        var canvas = new TextCanvas(100, 40);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    private String card(int slot) {
        var panels = game.services().menuPanels();
        var size = panels.hover(menu().orElseThrow(), menu().orElseThrow().item(slot).orElseThrow(), false, Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
        if (size.height() == 0) return "";
        var canvas = new TextCanvas(100, 40);
        panels.hoverDrawList().replay(canvas);
        return canvas.toString();
    }

    private java.util.Optional<io.github.maltenn.skyblockultimate.api.skyblock.Menu> menu() {
        return game.kernel().services().get(SkyblockState.class).menu();
    }

    private static void has(String shown, String... parts) {
        for (String part : parts) assertTrue(shown.contains(part), part + " in\n" + shown);
    }

    private void all() {
        open(chip(18, "Sowledge Chip", "Level 9/10", "", "Cost", "1,150,000 Sowdust"),
                chip(19, "Cropshot Chip", "Level 10/10", "Redeem 3 more Cropshot Chips to upgrade this chip to EPIC!"),
                chip(20, "Vermin Vaporizer Chip", "Level 1/10", "Cost", "100,000 Sowdust"),
                chip(21, "Evergreen Chip", "Level 20/20"),
                chip(22, "Overdrive Chip", "Level 15/15"),
                new SlotItem(23, "minecraft:gray_dye", null, 1, GameText.of("Quickdraw Chip"), List.of(GameText.of("Level 0/10"))),
                chip(53, "Reset Chips", "Level 1/10", " - 250,000,000 Sowdust"));
    }

    @Test
    void cheapestLevelFirstThenTheCappedOnes() {
        all();
        String shown = panel();
        has(shown, "Chips", "1M", "Vermin Vaporizer 2", "100k", "Sowledge 10", "1.2M", "Cropshot Epic", "3 chips · 1.8M",
                "Overdrive Legendary", "up to 16 chips");
        assertTrue(shown.indexOf("Vermin") < shown.indexOf("Sowledge") && shown.indexOf("Sowledge") < shown.indexOf("Cropshot"));
        assertFalse(shown.contains("Evergreen") || shown.contains("Quickdraw") || shown.contains("250M"), shown);
        assertEquals("Vermin Vaporizer", values.get(Chips.NEXT).orElseThrow());
        assertEquals(100_000L, values.get(Chips.NEXT_COST).orElseThrow());
        game.accept(new Facts.MenuClosed(1));
        assertTrue(values.get(Chips.NEXT).isEmpty());
        assertFalse(panel().contains("Chips"), "the plot map may take its place");
    }

    @Test
    void theCardSaysWhatIsMissing() {
        all();
        has(card(18), "Level 10", "Missing", "150k", "SkyMart", "800 Brass");
        has(card(19), "Epic", "3 chips", "Bazaar", "1.8M", "1500 Brass", "Then to level 15", "8M Sowdust");
        has(card(22), "Legendary", "up to 16 chips", "Anita", "up to 32 Gold medals", "11.8M Sowdust");
        assertEquals("", card(21), "nothing is left to buy");
        sowdust("1,200,000");
        assertFalse(card(18).contains("Missing"));
        settings.set(Chips.HOVER, false);
        assertEquals("", card(20));
        settings.set(Chips.PANEL, false);
        assertEquals("", panel());
    }

    @Test
    void ironmanHasNoBazaar() {
        game.prices().valuation(Valuation.NPC);
        all();
        assertFalse(panel().contains("1.8M"));
        assertFalse(card(19).contains("Bazaar"));
        has(card(19), "SkyMart");
    }

    @Test
    void anUnknownShapeStaysQuiet() {
        open(chip(18, "Sowledge Chip", "A chip"), chip(19, "Cropshot Chip", "Level 3/10", "Price: a lot"));
        assertEquals("", panel(), "no price is shown, so none is claimed");
        assertTrue(values.get(Chips.NEXT).isEmpty());
        has(card(19), "Epic", "up to 4 chips");
    }
}
