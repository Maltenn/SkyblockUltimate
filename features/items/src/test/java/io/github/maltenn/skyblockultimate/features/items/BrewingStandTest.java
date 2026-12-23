package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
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
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The names while brewing are made up: no reference mod and no recording shows them. */
class BrewingStandTest {
    private static final String IDLE = "Place a potion or ingredient";
    private ReplayHarness game;
    private float width;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "dynamic", null));
    }

    @AfterEach
    void errors() {
        assertEquals(List.of(), game.errors());
    }

    private static SlotItem slot(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:potion", null, 1, GameText.of(name),
                List.of(lore).stream().map(GameText::of).toList());
    }

    private void open(String title, SlotItem... slots) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(slots)));
    }

    private void brew(String progress, String... lore) {
        open("Brewing Stand", slot(13, "Enchanted Glowstone Dust"), slot(21, progress, lore), slot(42, "Speed III Potion"));
    }

    private String panel() {
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        var panels = game.services().menuPanels();
        width = panels.update(new MenuContents(menu, List.of()), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer())).width();
        if (width == 0) return "";
        var canvas = new TextCanvas(100, 50);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    /** Every label our menu overlay puts on the stand, as slot and text. */
    private List<String> labels() {
        var found = new ArrayList<String>();
        game.kernel().services().get(SkyblockState.class).menu().ifPresent(menu -> menu.items().forEach(item ->
                game.services().slotOverlays().menuSlotDecoration(item, menu)
                        .ifPresent(mark -> found.add(item.slot() + " " + mark.text().orElseThrow()))));
        return found;
    }

    private void quiet() {
        assertEquals("", panel());
        assertEquals(List.of(), labels());
    }

    @Test
    void brewingShowsTheTimeOnItsSlotAndTheNamesBeside() {
        brew("Brewing... 12s");
        assertEquals(List.of("21 12s"), labels());
        String card = panel();
        for (String text : List.of("Brewing", "12s", "Enchanted", "Glowstone Dust", "Speed III Potion")) {
            assertTrue(card.contains(text), card);
        }
        assertTrue(width <= 120, "width " + width);
    }

    @Test
    void timeFormsAndLore() {
        for (String[] form : new String[][] {{"Time Left: 1m 5s", "1:05"}, {"0:12", "12s"}, {"8.5s remaining", "8s"}}) {
            brew(form[0]);
            assertEquals(List.of("21 " + form[1]), labels());
        }
        brew("Mixing", "Brewing Time: 20s", "Time Remaining: 7s");
        assertEquals(List.of("21 7s"), labels());
    }

    @Test
    void anUnreadableNameStaysOffTheSlotAndInThePanel() {
        brew("Supercalifragilisticexpialidocious Mixture", "Brewing Time: 20s");
        assertEquals(List.of(), labels());
        String card = panel();
        assertTrue(card.contains("Supercalifragilis\u2026") && card.contains("Mixture"), card);
        assertTrue(width <= 120, "width " + width);
    }

    @Test
    void idleBlankAndEmptySlotsShowNothing() {
        brew(IDLE, "Time Left: 5s");
        quiet();
        brew(" ");
        quiet();
        open("Brewing Stand", slot(13, "Nether Wart"), slot(42, "Awkward Potion"));
        quiet();
        open("Brewing Stand", slot(13, IDLE), slot(21, "3s"), slot(42, " "));
        assertEquals(List.of("21 3s"), labels());
        assertEquals("", panel());
    }

    @Test
    void otherMenusAndTheVanillaStandStayUntouched() {
        open("Brewing Stand Recipe", slot(13, "Nether Wart"), slot(21, "12s"), slot(42, "Awkward Potion"));
        quiet();
        game.accept(new Facts.Location("lobby1", "MAIN", null, null, null));
        brew("12s");
        quiet();
    }

    @Test
    void theSwitchWorksWhileTheMenuIsOpen() {
        brew("12s");
        assertFalse(panel().isEmpty());
        game.kernel().settings().set(SlotText.BREWING, false);
        quiet();
        game.kernel().settings().set(SlotText.BREWING, true);
        assertFalse(panel().isEmpty());
        assertEquals(List.of("21 12s"), labels());
    }

    @Test
    void aWarpLeavesNothingBehind() {
        brew("12s");
        assertFalse(panel().isEmpty());
        game.warp("mini2B", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        quiet();
        brew("9s");
        assertEquals(List.of("21 9s"), labels());
        assertTrue(game.alerts().isEmpty(), game.alerts().toString());
    }

    @Test
    void aPotionKeepsItsLevel() {
        var potion = SlotLabelsTest.item("{\"id\":\"POTION\",\"potion_level\":3}", "Speed III Potion");
        brew("12s");
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        assertEquals(Optional.of(SlotDecoration.text("3", SlotText.WHITE)),
                game.services().slotOverlays().decoration(potion, menu));
    }
}
