package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.ChestReveal.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Comfort;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ChestRevealTest {
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private Menu menu;
    private Instant now = Instant.EPOCH;
    private final List<Map<String, Object>> events = new ArrayList<>();
    private final ElementLayout layout = new ElementLayout(new FixedWidthMeasurer());

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().services().get(Settings.class);
        values = game.kernel().services().get(Values.class);
        settings.set(io.github.maltenn.skyblockultimate.api.price.BazaarTax.SETTING, 0L);
        game.services().triggers().listen(Id.of("dungeon.chest_revealed"), events::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "dungeon", null));
        game.prices().bazaar("A", 9_000_000, 5_000_000).bazaar("ESSENCE_WITHER", 10, 5);
        enable(true);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void enable(boolean on) {
        settings.set(Setting.toggle("dungeons.chest_reveal.enabled", false), on);
        game.kernel().features().refresh();
    }

    private SlotItem item(int slot, String id, String name, String... lore) {
        return new SlotItem(slot, slot == 9 ? "minecraft:black_stained_glass_pane" : "minecraft:stone",
                id, 1, GameText.of(name), Arrays.stream(lore).map(GameText::of).toList());
    }

    private void open(String title) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        contents("Apple", "FREE");
    }

    private void contents(String name, String status) {
        game.accept(new Facts.MenuContents(1, List.of(item(9, "PANE", "Pane"), item(10, "A", name),
                item(11, null, "Wither Essence x8"), item(12, null, "Thorn Shard"),
                item(13, "SHARD", "Reroll Shard"), item(31, null, "Open Reward Chest", status),
                item(32, null, "Reroll Chest"))));
        menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    private float panel() {
        var stack = new SkyblockItem("A", Optional.empty(), "Apple", List.of(), 1, Optional.of(Rarity.EPIC),
                "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
        return game.services().menuPanels().update(new MenuContents(Optional.of(menu), List.of(stack)),
                Themes.MODERN, layout).height();
    }

    private String picture(int slot) {
        return game.services().slotOverlays().menuPicture(menu.item(slot).orElseThrow(), menu)
                .map(MenuItem::itemId).orElse("");
    }

    private void hover(int slot, boolean shift) {
        game.services().menuPanels().hover(menu, menu.item(slot).orElseThrow(), shift, Themes.MODERN, layout);
        advance(1);
    }

    private void advance(long ms) {
        now = now.plusMillis(ms);
        game.ticks(1);
    }

    private void idle() {
        assertFalse(game.services().slotOverlays().hasMenuPictures());
        assertTrue(values.get(ACTIVE).isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Obsidian", "Obsidian Chest", "Bedrock", "Bedrock Chest"})
    void rankedTurnsAndProfit(String title) {
        open(title);
        assertTrue(values.get(ACTIVE).orElseThrow());
        assertEquals("minecraft:" + (title.startsWith("Bedrock") ? "bedrock" : "obsidian"), picture(10));
        assertEquals("Apple", menu.item(10).orElseThrow().name());
        for (int slot : List.of(9, 13, 31, 32)) assertEquals("", picture(slot));
        assertEquals(0, panel());
        assertTrue(values.get(ChestProfit.OPEN_PROFIT).isPresent());
        var overlays = game.services().slotOverlays();
        assertEquals(Optional.of(SlotDecoration.highlight(0)), overlays.menuSlotDecoration(menu.item(12).orElseThrow(), menu));
        advance(390);
        assertEquals("", picture(12));
        assertTrue(overlays.menuSlotDecoration(menu.item(12).orElseThrow(), menu).isEmpty());
        advance(1520);
        assertEquals("minecraft:purple_stained_glass_pane", picture(10));
        advance(90);
        idle();
        assertTrue(panel() > 0);
        advance(1000);
        assertEquals(List.of("sound RARE"), game.alerts());
        assertEquals(List.of(Map.of("tier", title.split(" ")[0], "best", "Apple", "value", 5_000_000L,
                "skipped", "false")), events);
    }

    @Test
    void hoverAndReroll() {
        open("Bedrock");
        panel();
        hover(10, false);
        hover(10, false);
        assertFalse(picture(10).isEmpty());
        hover(11, false);
        assertEquals("", picture(11));
        assertFalse(picture(12).isEmpty());
        hover(31, false);
        idle();
        game.accept(new Facts.MenuClosed(1));
        open("Bedrock");
        idle();
        contents("Another", "FREE");
        assertFalse(picture(10).isEmpty());
        hover(10, true);
        idle();
        contents("Third", "FREE");
        hover(11, false);
        hover(32, false);
        idle();
        assertEquals(3, events.size());
        assertTrue(events.stream().allMatch(e -> e.get("skipped").equals("true")));
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void controlsAndClaimed() {
        open("Emerald");
        idle();
        settings.set(BEDROCK, false);
        open("Bedrock");
        idle();
        settings.set(OBSIDIAN, false);
        open("Obsidian");
        idle();
        settings.set(OBSIDIAN, true);
        contents("Apple", "Already opened!");
        idle();
        contents("Apple", "FREE");
        assertFalse(picture(10).isEmpty());
        game.accept(new Facts.MenuClosed(1));
        idle();
        open("Obsidian");
        idle();
        enable(false);
        open("Obsidian");
        assertTrue(panel() > 0);
        idle();
        enable(true);
        open("Obsidian");
        assertFalse(picture(10).isEmpty());
        enable(false);
        idle();
        assertTrue(panel() > 0);
    }

    @Test
    void warpCancelsSilentlyAndKeepsHistory() {
        open("Bedrock");
        panel();
        advance(400);
        game.warp("mini2", "dungeon_hub", "Apple", "abc");
        idle();
        advance(2500);
        assertTrue(events.isEmpty());
        assertTrue(game.alerts().isEmpty());
        open("Obsidian");
        idle();
        settings.set(CROESUS, true);
        open("Bedrock");
        idle();
        open("Obsidian");
        assertFalse(picture(10).isEmpty());
    }

    @Test
    void noContentsFallsBackToSlotOrderAndNoQuoteNeverWaits() {
        settings.set(SECONDS, 1L);
        open("Bedrock");
        advance(391);
        assertEquals("", picture(10));
        panel();
        advance(609);
        idle();
        assertEquals("Thorn Shard", events.getFirst().get("best"));
        contents("New", "FREE");
        game.services().menuPanels().update(new MenuContents(Optional.of(menu), List.of()), Themes.MODERN, layout);
        advance(1000);
        idle();
        assertEquals(2, events.size());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void lateSlotsShareDeadlineAndAnOpenButtonAloneIsEnough() {
        game.accept(new Facts.MenuOpened(1, GameText.of("Bedrock"), 54));
        game.accept(new Facts.MenuContents(1, List.of(item(10, "A", "Apple"),
                item(31, null, "Open Reward Chest", "FREE"))));
        assertTrue(values.get(ACTIVE).orElseThrow());
        advance(200);
        contents("Apple", "FREE");
        assertFalse(picture(11).isEmpty());
        panel();
        advance(1800);
        idle();
        assertEquals(1, events.size());
        assertEquals("Apple", events.getFirst().get("best"));
    }

    @Test
    void missingQuotesAndBoundedHistory() {
        game.accept(new Facts.MenuOpened(1, GameText.of("Obsidian"), 54));
        for (int i = 0; i <= 32; i++) {
            game.accept(new Facts.MenuContents(1, List.of(item(10, "UNKNOWN", "Unknown " + i),
                    item(31, null, "Open Reward Chest", "FREE"))));
            menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
            game.services().menuPanels().update(new MenuContents(Optional.of(menu), List.of()), Themes.MODERN, layout);
            advance(2000);
            idle();
        }
        assertEquals(33, events.size());
        assertTrue(events.stream().allMatch(e -> e.get("value").equals(0L)));
        assertTrue(game.alerts().isEmpty());
        game.accept(new Facts.MenuContents(1, List.of(item(10, "UNKNOWN", "Unknown 1"),
                item(31, null, "Open Reward Chest", "FREE"))));
        idle();
        game.accept(new Facts.MenuContents(1, List.of(item(10, "UNKNOWN", "Unknown 0"),
                item(31, null, "Open Reward Chest", "FREE"))));
        assertTrue(values.get(ACTIVE).orElseThrow());
    }

    @Test
    void soundControlsAndBuyPrice() {
        settings.set(SOUND_VALUE, 5_000_001L);
        open("Bedrock");
        panel();
        advance(2000);
        settings.set(ChestProfit.PRICE, "buy");
        settings.set(SOUND, false);
        open("Obsidian");
        panel();
        advance(2000);
        assertEquals(9_000_000L, events.getLast().get("value"));
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void nothingFlashesForAPlayerWhoWantsNoFlashes() {
        values.publish(Comfort.NO_FLASHES).set(true);
        open("Bedrock");
        panel();
        assertEquals("minecraft:bedrock", picture(10));
        advance(1910);
        assertEquals("minecraft:bedrock", picture(10), "the cover stays where the pane would flash");
        advance(90);
        idle();
        assertEquals(1, events.size());
    }
}
