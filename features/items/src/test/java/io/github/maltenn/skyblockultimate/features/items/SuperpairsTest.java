package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class SuperpairsTest {
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private final List<Map<String, Object>> ready = new ArrayList<>();
    private final List<Map<String, Object>> finished = new ArrayList<>();
    private final List<Map<String, Object>> started = new ArrayList<>();
    private final List<Map<String, Object>> power = new ArrayList<>();
    private static final String TITLE = "Superpairs (Supreme)";
    private static final String ANY = "Click any button!";

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().services().get(Settings.class);
        values = game.kernel().services().get(Values.class);
        var triggers = game.services().triggers();
        triggers.listen(Id.of("items.superpairs_match_ready"), ready::add);
        triggers.listen(Id.of("items.superpairs_finished"), finished::add);
        triggers.listen(Id.of("items.superpairs_started"), started::add);
        triggers.listen(Id.of("items.superpairs_powerup"), power::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "dynamic", null));
        profile(1);
    }

    @AfterEach void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(game.alerts().isEmpty());
    }

    private void profile(int id) {
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: " + (id == 1 ? "Apple" : "Banana")), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-00000000000" + id), false));
    }

    private void open(String title) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        show(14, ANY, Map.of());
    }

    private void show(int clicks, String hint, Map<Integer, String> up) {
        var items = new ArrayList<SlotItem>();
        items.add(new SlotItem(4, "minecraft:clock", null, 1, GameText.of("Remaining Clicks: " + clicks), List.of(), false));
        for (int slot : SuperpairsTier.SUPREME.grid()) {
            String name = up.getOrDefault(slot, hint);
            items.add(new SlotItem(slot, up.containsKey(slot) ? "minecraft:apple" : "minecraft:cyan_stained_glass",
                    null, 1, GameText.of(name), name.equals("+3") ? List.of(GameText.of("Superpairs Powerup")) : List.of(), false));
        }
        game.accept(new Facts.MenuContents(1, items));
    }

    private Menu menu() {
        return game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    private Optional<SlotDecoration> mark(int slot) {
        return game.services().slotOverlays().menuSlotDecoration(menu().item(slot).orElseThrow(), menu());
    }

    private String panel(int hover) {
        var panels = game.services().menuPanels();
        var layout = new ElementLayout(new FixedWidthMeasurer());
        var canvas = new TextCanvas(320, 300);
        if (hover < 0) {
            panels.update(new MenuContents(Optional.of(menu()), List.of()), Themes.MODERN, layout);
            panels.drawList().replay(canvas);
        } else {
            panels.hover(menu(), menu().item(hover).orElseThrow(), false, Themes.MODERN, layout);
            panels.hoverDrawList().replay(canvas);
        }
        return canvas.toString();
    }

    @Test void roundAndLiveSettings() {
        open(TITLE);
        assertEquals(List.of(Map.of("tier", "supreme", "cards", 28L)), started);
        assertEquals(14L, values.get(Superpairs.CLICKS_LEFT).orElseThrow());
        show(13, "Click a second button!", Map.of(10, "Apple"));
        show(12, ANY, Map.of(10, "Apple", 11, "Pear"));
        show(12, ANY, Map.of());
        assertEquals(2L, values.get(Superpairs.SEEN_ONCE).orElseThrow());
        assertEquals("A", mark(10).orElseThrow().text().orElseThrow());
        assertEquals(PairMarks.SINGLE, mark(11).orElseThrow().highlight().orElseThrow());
        assertTrue(mark(12).isEmpty());
        assertTrue(panel(10).contains("Partner not seen yet"));
        show(11, "Click a second button!", Map.of(12, "Apple"));
        show(11, "Click a second button", Map.of(12, "Apple"));
        assertEquals(List.of(Map.of("label", "Apple", "letter", "A")), ready);
        assertTrue(values.get(Superpairs.MATCH_READY).orElseThrow());
        assertEquals(25L, values.get(Superpairs.UNSEEN).orElseThrow());
        assertEquals(PairMarks.READY, mark(10).orElseThrow().highlight().orElseThrow());
        assertTrue(panel(-1).contains("Partner known"));
        assertTrue(panel(10).contains("row 2, column 4"));
        assertFalse(panel(12).contains("Apple"));
        settings.set(Superpairs.LETTERS, false);
        assertEquals("!", mark(10).orElseThrow().text().orElseThrow());
        settings.set(Superpairs.MATCH_HINT, false);
        assertTrue(mark(10).orElseThrow().text().isEmpty());
        settings.set(Superpairs.MARKS, false);
        assertTrue(mark(10).isEmpty());
        settings.set(Superpairs.ADVICE, false);
        assertFalse(panel(-1).contains("Partner known"));
        settings.set(Superpairs.HOVER, false);
        assertFalse(panel(10).contains("Apple"));
        settings.set(Superpairs.PANEL, false);
        assertFalse(panel(-1).contains("Superpairs"));
        settings.set(Superpairs.MARKS, true);
        show(10, ANY, Map.of(10, "Apple", 12, "Apple"));
        assertEquals(1L, values.get(Superpairs.COLLECTED).orElseThrow());
        assertTrue(mark(10).isEmpty());
        settings.set(Superpairs.DIM_COLLECTED, true);
        assertEquals(PairMarks.DIM, mark(10).orElseThrow().highlight().orElseThrow());
        settings.set(Setting.toggle("items.superpairs.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(mark(10).isEmpty());
        assertTrue(values.get(Superpairs.TIER).isEmpty());
    }

    @Test void adviceAndPowerup() {
        open(TITLE);
        show(9, "Next button is instantly rewarded!", Map.of(11, "+3"));
        assertTrue(panel(-1).contains("Instant Find"));
        show(8, ANY, Map.of(11, "+3", 10, "Apple"));
        show(7, ANY, Map.of(11, "+3", 12, "Apple"));
        show(1, ANY, Map.of());
        assertEquals(1, power.size());
        assertEquals(1L, values.get(Superpairs.KNOWN_PAIRS).orElseThrow());
        assertEquals(PairMarks.PAIR, mark(10).orElseThrow().highlight().orElseThrow());
        assertTrue(panel(-1).contains("Enough clicks for 0 of 1"));
    }

    @Test void shortOfClicksTheDearestPairsComeFirst() {
        game.prices().name("SMALL_THING", "Small Thing").name("DEAR_THING", "Dear Thing")
                .bazaar("SMALL_THING", 10, 1_000).bazaar("DEAR_THING", 10, 5_000_000);
        open(TITLE);
        show(12, ANY, Map.of(10, "Small Thing", 11, "Dear Thing", 12, "36k Enchanting Exp"));
        assertEquals("36k", mark(12).orElseThrow().text().orElseThrow());
        show(11, "Click a second button!", Map.of(13, "Small Thing"));
        show(10, ANY, Map.of());
        show(9, "Click a second button!", Map.of(14, "Dear Thing"));
        show(8, "Click a second button!", Map.of(15, "36k Enchanting Exp"));
        show(5, ANY, Map.of());
        String text = panel(-1);
        assertTrue(text.contains("5M · B") && text.contains("36k XP · C"), text);
        assertTrue(text.indexOf("Dear Thing") < text.indexOf("Small Thing"), text);
        assertTrue(text.contains("Enough clicks for 2 of 3: take B, A"), text);
        assertEquals(PairMarks.PAIR, mark(11).orElseThrow().highlight().orElseThrow());
        assertEquals(PairMarks.SINGLE, mark(15).orElseThrow().highlight().orElseThrow());
        assertTrue(panel(11).contains("Worth"), panel(11));
    }

    @Test void unrelatedMenus() {
        for (String title : List.of("Superpairs ➜ Stakes", "Chest")) {
            open(title);
            show(10, ANY, Map.of(10, "Apple"));
            show(9, ANY, Map.of());
            assertTrue(mark(10).isEmpty());
            assertFalse(panel(-1).contains("Superpairs"));
            assertTrue(values.get(Superpairs.TIER).isEmpty());
        }
        assertTrue(started.isEmpty());
    }

    @Test void historyOnRewardsAndClose() {
        open(TITLE);
        show(12, ANY, Map.of(10, "Apple", 11, "Apple"));
        open("Superpairs Rewards");
        game.accept(new Facts.MenuClosed(1));
        assertEquals(List.of(Map.of("tier", "supreme", "collected", 1L, "seen", 2L, "clicks_unused", 12L)), finished);
        assertTrue(values.get(Superpairs.TIER).isEmpty());
        assertTrue(values.get(Superpairs.CLICKS_LEFT).isEmpty());
        open(TITLE);
        assertEquals(1L, values.get(Superpairs.GAMES).orElseThrow());
        assertEquals(1L, values.get(Superpairs.BEST).orElseThrow());
        show(13, ANY, Map.of(10, "Pear"));
        game.accept(new Facts.MenuClosed(1));
        assertEquals(2, finished.size());
        profile(2);
        open(TITLE);
        assertEquals(0L, values.get(Superpairs.GAMES).orElseThrow());
        profile(1);
        assertTrue(values.get(Superpairs.TIER).isEmpty());
        game.accept(new Facts.MenuClosed(1));
        open(TITLE);
        assertEquals(2L, values.get(Superpairs.GAMES).orElseThrow());
    }

    private Optional<String> picture(int slot) {
        return game.services().slotOverlays().menuPicture(menu().item(slot).orElseThrow(), menu()).map(i -> i.name());
    }

    @Test void turnedCardsKeepTheirPictureOnlyWhileFaceDown() {
        open(TITLE);
        show(13, "Click a second button!", Map.of(10, "Apple"));
        assertTrue(picture(10).isEmpty());
        show(12, ANY, Map.of(10, "Apple", 11, "Pear"));
        show(12, ANY, Map.of());
        assertEquals(Optional.of("Apple"), picture(10));
        assertEquals(Optional.of("Pear"), picture(11));
        assertTrue(picture(12).isEmpty());
        // Pictures only: what the slot really holds stays what it is.
        assertEquals("minecraft:cyan_stained_glass", menu().item(10).orElseThrow().itemId());
        show(11, "Click a second button!", Map.of(10, "Apple"));
        assertTrue(picture(10).isEmpty());
        settings.set(Superpairs.ITEMS, false);
        assertFalse(game.services().slotOverlays().hasMenuPictures());
        assertTrue(picture(11).isEmpty());
        settings.set(Superpairs.ITEMS, true);
        assertEquals(Optional.of("Pear"), picture(11));
        game.accept(new Facts.MenuClosed(1));
        assertFalse(game.services().slotOverlays().hasMenuPictures());
    }
}
