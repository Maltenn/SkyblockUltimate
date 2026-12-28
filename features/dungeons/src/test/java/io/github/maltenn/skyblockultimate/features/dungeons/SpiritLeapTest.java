package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.SpiritLeap.*;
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
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SpiritLeapTest {
    private ReplayHarness game;
    private SkyblockState state;
    private Settings settings;
    private Values values;
    private Instant now = Instant.EPOCH;
    private final List<Map<String, Object>> opened = new ArrayList<>();
    private final List<Map<String, Object>> leaped = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        state = game.kernel().services().get(SkyblockState.class);
        settings = game.kernel().services().get(Settings.class);
        values = game.kernel().services().get(Values.class);
        game.services().triggers().listen(Id.of("dungeon.leap_menu_opened"), opened::add);
        game.services().triggers().listen(Id.of("dungeon.leaped"), leaped::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "dungeon", null));
        tab("Mage XLII");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void tab(String role) {
        var lines = List.of("Party (4)", "[312] [MVP+] Player1 ♲ (" + role + ")", "[VIP] Player2 (Tank XL)",
                "Player3 (Healer)", "[88] Player4 (Archer)", "", "Dungeon: Catacombs", "Opened Rooms: 3");
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, lines.stream().map(GameText::of).toList()));
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private Menu open(String title) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        contents("Click to teleport!");
        return state.menu().orElseThrow();
    }

    private void contents(String lore) {
        game.accept(new Facts.MenuContents(1, List.of(
                head(10, "Player1", lore), head(13, "Player2", "Click to teleport!"),
                head(16, "Player3", "This player is dead!"),
                new SlotItem(17, "minecraft:stone", null, 1, GameText.of("Player4"), List.of()))));
    }

    private static SlotItem head(int slot, String name, String lore) {
        return new SlotItem(slot, "minecraft:player_head", null, 1, GameText.of(name), List.of(GameText.of(lore)));
    }

    private Optional<SlotDecoration> decoration(Menu menu, int slot) {
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu);
    }

    private String panel() {
        var panels = game.services().menuPanels();
        panels.update(new MenuContents(state.menu(), List.of()), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
        StringBuilder text = new StringBuilder();
        Painter reader = (Painter) Proxy.newProxyInstance(Painter.class.getClassLoader(), new Class<?>[]{Painter.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("text")) text.append(args[0]);
                    else if (args != null && List.of(args).contains(MapCardTest.RIM)) text.append(MapCardTest.YOU);
                    return null;
                });
        panels.drawList().replay(reader);
        return text.toString();
    }

    @Test
    void countsOnceAfterContentsAndWithdrawsOnClose() {
        game.accept(new Facts.MenuOpened(1, GameText.of("Spirit Leap"), 54));
        assertTrue(opened.isEmpty());
        contents("Click to teleport!");
        Menu menu = state.menu().orElseThrow();
        assertFalse(menu.known());
        assertEquals(new SlotDecoration(Optional.of("M"), 0xFFFFFF, OptionalInt.of(DungeonClass.MAGE.tint)),
                decoration(menu, 10).orElseThrow());
        assertEquals(new SlotDecoration(Optional.of("DEAD"), 0xFFFFFF, OptionalInt.of(0xA0000000)),
                decoration(menu, 16).orElseThrow());
        assertTrue(decoration(menu, 17).isEmpty());
        assertEquals(2L, values.get(TARGETS).orElseThrow());
        assertTrue(panel().contains("Spirit Leap2/3"), panel());
        contents("Player is offline!");
        assertEquals(1L, values.get(TARGETS).orElseThrow());
        assertEquals("OFF", decoration(state.menu().orElseThrow(), 10).orElseThrow().text().orElseThrow());
        assertEquals(List.of(Map.of("ready", 2L, "dead", 1L, "offline", 0L)), opened);
        game.accept(new Facts.MenuClosed(1));
        assertTrue(values.get(TARGETS).isEmpty());
        assertTrue(decoration(menu, 10).isEmpty());
        assertTrue(panel().isEmpty());
        chat("[MVP+] Player1 has obtained Wither Key!");
        open("Teleport to Player");
        assertEquals(2, opened.size());
        assertTrue(panel().contains("Player1Lv 42 · Wither key"), panel());
    }

    @Test
    void theMapSaysWhoIsWhere() {
        open("Spirit Leap");
        assertFalse(panel().contains("m"), panel());
        settings.set(Setting.toggle("dungeons.map.enabled", true), false);
        game.kernel().features().refresh();
        try (var map = values.publish(MapCard.KEY)) {
            var f = new MapFixtures().tile(0, MapColors.GREEN).tile(1, 63);
            map.set(new MapCard(f.decode(), f.layout, new MapMarks(List.of(new MapMarks.Player(1, "Player1", DungeonClass.MAGE)), false,
                    List.of(new MapMarks.Spot(33, 13, "Player1", DungeonClass.MAGE))), new MapMarks.Spot(13, 13, "", null), 0, "↑",
                    new MapCard.Options(10, true, true, true, true, true, true, true, true, false, MapPalette.DEFAULTS),
                    Map.of(1, "Altar"), Map.of(), -1));
            game.services().menuPanels().refresh();
            assertTrue(panel().contains("Player1Lv 42 · Altar ~30 m"), panel());
            assertTrue(panel().contains(MapCardTest.YOU), "the map is below");
            assertFalse(panel().contains("Entrance"), "without its colour key");
            settings.set(SpiritLeap.MAP, false);
            settings.set(SpiritLeap.ROOMS, false);
            assertFalse(panel().contains("Altar"), panel());
            assertFalse(panel().contains(MapCardTest.YOU));
        }
    }

    @Test
    void runTrackingAndElapsedTime() {
        floor("F6");
        chat("Player1 has obtained Wither Key!");
        chat("Player1 has obtained Blood Key!");
        chat("You have teleported to Player1!");
        assertEquals("Player1", values.get(LAST_LEAP).orElseThrow());
        assertEquals(List.of(Map.of("player", "Player1", "class", "mage", "seconds", 72L)), leaped);
        chat(" ☠ Player1 was killed by Crypt Lurker and became a ghost.");
        tab("DEAD");
        open("Spirit Leap");
        assertTrue(panel().contains("Lv 42 · Dead 0s · Wither key · Blood key · Last"), panel());
        now = now.plusSeconds(12);
        chat("Player1 opened a WITHER door!");
        chat("The BLOOD DOOR has been opened!");
        for (int i = 0; i < 20; i++) game.services().menuPanels().tick();
        assertTrue(panel().contains("Dead 12s · Last"), panel());
        assertFalse(panel().contains("key"));
        floor("F7");
        assertTrue(values.get(LAST_LEAP).isEmpty());
        assertEquals("?", decoration(state.menu().orElseThrow(), 10).orElseThrow().text().orElseThrow());
    }

    /** Any teammate can use a key, whoever picked it up. */
    @Test
    void aDoorTakesTheKeyOfWhoeverHasOne() {
        floor("F6");
        chat("Player1 has obtained Wither Key!");
        chat("A Wither Key was picked up!");
        open("Spirit Leap");
        assertTrue(panel().contains("Wither key"), panel());
        chat("Player2 opened a WITHER door!");
        for (int i = 0; i < 20; i++) game.services().menuPanels().tick();
        assertFalse(panel().contains("Wither key"), panel());
    }

    @Test
    void aKeyWithoutANameIsUsedBeforeSomeoneElses() {
        floor("F6");
        chat("Player1 has obtained Wither Key!");
        now = now.plusSeconds(5);
        chat("A Wither Key was picked up!");
        open("Spirit Leap");
        chat("Player2 opened a WITHER door!");
        for (int i = 0; i < 20; i++) game.services().menuPanels().tick();
        assertTrue(panel().contains("Wither key"), panel());
        chat("Player2 opened a WITHER door!");
        for (int i = 0; i < 20; i++) game.services().menuPanels().tick();
        assertFalse(panel().contains("Wither key"), panel());
    }

    private void floor(String floor) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(
                GameText.of("The Catacombs (" + floor + ")"), GameText.of("Time Elapsed: 1m 12s"))));
    }

    @Test
    void liveSettingsAndFeatureSwitch() {
        var menu = open("Spirit Leap");
        settings.set(SLOT_LEVEL, true);
        assertEquals("M42", decoration(menu, 10).orElseThrow().text().orElseThrow());
        settings.set(NUMBERS, true);
        assertEquals("3M", decoration(menu, 10).orElseThrow().text().orElseThrow());
        settings.set(SORT, "ready_first");
        assertEquals("2M", decoration(menu, 10).orElseThrow().text().orElseThrow());
        settings.set(CLASS_ORDER, "mage, junk");
        assertEquals("1M", decoration(menu, 10).orElseThrow().text().orElseThrow());
        settings.set(DIM_UNAVAILABLE, false);
        assertEquals(SlotDecoration.text("DEAD", 0xFFFFFF), decoration(menu, 16).orElseThrow());
        settings.set(SLOTS, false);
        assertTrue(decoration(menu, 10).isEmpty());
        assertFalse(panel().isEmpty());
        settings.set(SLOTS, true);
        settings.set(PANEL, false);
        assertTrue(panel().isEmpty());
        assertTrue(decoration(menu, 10).isPresent());
        settings.set(PANEL, true);
        assertFalse(panel().isEmpty());
        chat("You have teleported to Player1!");
        settings.set(Setting.toggle("dungeons.leap.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(decoration(menu, 10).isEmpty());
        assertTrue(panel().isEmpty());
        assertTrue(values.get(TARGETS).isEmpty());
        assertTrue(values.get(LAST_LEAP).isEmpty());
        chat("You have teleported to Player2!");
        assertEquals(List.of(Map.of("player", "Player1", "class", "mage", "seconds", -1L)), leaped);
    }

    @Test
    void unrelatedMenus() {
        open("Spirit Leap");
        for (String title : List.of("Spirit Leap Shop", "Croesus")) {
            var menu = open(title);
            assertTrue(decoration(menu, 10).isEmpty());
            assertTrue(panel().isEmpty(), panel());
            assertTrue(values.get(TARGETS).isEmpty());
        }
        assertEquals(1, opened.size());
    }

    @Test
    void tallRowsSayTheSame() {
        open("Spirit Leap");
        int flat = panel().length();
        settings.set(SpiritLeap.TALL, true);
        assertTrue(panel().contains("Player1Lv 42"), panel());
        assertEquals(flat, panel().length());
        settings.set(SpiritLeap.CHIPS, false);
        assertTrue(panel().contains("Player1Mage 42"), panel());
    }
}
