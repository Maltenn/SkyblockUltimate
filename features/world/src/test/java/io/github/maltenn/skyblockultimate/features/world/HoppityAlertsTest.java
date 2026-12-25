package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class HoppityAlertsTest {
    private static final String HEADER = "✆ Hoppity ✆ ";
    private static final String ANSWER = "[NPC] Hoppity: ✆ What's up, oBlazin?";
    private static final String LUNCH = "Chocolate Lunch Egg";
    private static final String FISH = "Rabbit the Fish";
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";
    private static final ValueKey<String> LINE = ValueKey.of("sbu.alert.line", String.class);
    private final List<String> events = new ArrayList<>();
    private final ElementLayout layout = new ElementLayout(new FixedWidthMeasurer());
    private ReplayHarness game;
    private SkyblockState sky;

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                feature -> Set.of("world.hoppity_call", "world.hoppity_fish").contains(feature.id().value()),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "hub", "Apple", PROFILE);
        sky = game.kernel().services().get(SkyblockState.class);
        game.services().triggers().listenAll((id, data) -> {
            if (id.value().startsWith("world.hoppity_")) events.add(id.value().substring(14) + data.getOrDefault("meal", ""));
        });
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }
    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }
    private void open(String title) { game.accept(new Facts.MenuOpened(1, GameText.of(title), 27)); }
    private void close() { game.accept(new Facts.MenuClosed(1)); }
    private void items(SlotItem... slots) { game.accept(new Facts.MenuContents(1, List.of(slots))); }
    private SlotItem item(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:player_head", null, 1, GameText.of(name),
                Arrays.stream(lore).map(GameText::of).toList());
    }
    private int mark(int slot) {
        Menu menu = sky.menu().orElseThrow();
        return menu.item(slot).flatMap(item -> game.services().slotOverlays().menuSlotDecoration(item, menu))
                .map(decoration -> decoration.highlight().orElse(0)).orElse(0);
    }
    private boolean panel() {
        return game.services().menuPanels().update(new MenuContents(sky.menu(), List.of()), Themes.MODERN, layout)
                .height() > 0;
    }

    @Test void onlyTheWholeHoppityHeaderRings() {
        for (int n = 1; n <= 3; n++) {
            String line = "✆ " + "RING... ".repeat(n);
            chat(line);
            chat(line.strip());
            chat(line + " [PICK UP]");
        }
        for (String other : List.of("✆ Maddox ✆ ", "[NPC] Fred: ✆ Hello", "[NPC] Kat: ✆ Hello",
                "Party > Bob: " + HEADER, "Bob: " + HEADER, ANSWER)) chat(other);
        assertTrue(events.isEmpty());
        assertTrue(game.said().isEmpty());
        game.kernel().settings().set(HoppityCall.SOUND, true);
        chat(HEADER + "RING...");
        chat(HEADER);
        chat("✆ RING... RING...  [PICK UP]");
        assertEquals("Hoppity is calling · rabbit for sale", game.session().values().get(LINE).orElseThrow());
        assertEquals(List.of("sound PING"), game.alerts());
        assertEquals(7L, game.session().values().get(HoppityCall.LEFT).orElseThrow());
        game.ticks(40);
        assertEquals(5L, game.session().values().get(HoppityCall.LEFT).orElseThrow());
        chat("Bob: " + ANSWER);
        chat(ANSWER + " ");
        assertTrue(game.session().values().get(HoppityCall.LEFT).isEmpty());
        game.kernel().settings().set(HoppityCall.SECONDS, 3L);
        chat(HEADER.strip());
        game.ticks(59);
        chat(HEADER);
        assertEquals(List.of("call", "call_answered", "call"), events);
        game.ticks(101);
        assertEquals(List.of("call", "call_answered", "call", "call_missed"), events);
        assertEquals(2, game.said().size());
        assertTrue(game.session().values().get(HoppityCall.LEFT).isEmpty());
    }

    @Test void transfersAndRestartCancelWithoutMissing() {
        chat(HEADER);
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        chat(HEADER);
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "dynamic", null));
        chat(HEADER);
        game.kernel().events().post(new ProfileChanged(Optional.of("Apple"), "Banana"));
        chat(HEADER);
        open(LUNCH);
        items(item(12, FISH));
        game.warp("mini3", "hub", "Apple", PROFILE);
        game.ticks(160);
        assertEquals(List.of("call", "call", "call", "call", "fish_seenLunch"), events);
        assertTrue(game.session().values().get(HoppityCall.LEFT).isEmpty());
        assertFalse(panel());
        chat(HEADER);
        chat(ANSWER);
        assertEquals("call_answered", events.getLast());
    }

    @Test void lateFishAndFactoryChangeIndependently() {
        game.kernel().settings().set(HoppityFish.SOUND, true);
        open(LUNCH);
        assertEquals(Menu.UNKNOWN, sky.menu().orElseThrow().type());
        items(item(22, FISH), item(27, FISH), item(10, "Fish the Rabbit"), item(11, FISH + "!"));
        assertTrue(events.isEmpty());
        assertFalse(panel());
        var fish = item(12, FISH);
        var button = item(22, "Continue", "Other", "Click to open Chocolate Factory! ");
        items(fish);
        assertTrue(panel());
        items(button, fish);
        assertEquals(0x99FFBA28, mark(12));
        assertEquals(0x55EF4444, mark(22));
        items(button);
        assertFalse(panel());
        assertEquals(0, mark(22));
        items(fish, button);
        assertEquals(List.of("sound PING"), game.alerts());
        items(button);
        close();
        assertEquals(List.of("fish_seenLunch"), events);
        open(LUNCH);
        items(fish, button);
        chat("HOPPITY'S HUNT You found Rabbit the Fish! ");
        close();
        assertEquals(2, game.alerts().size());
        assertTrue(game.said().isEmpty());
    }

    private static SkyblockItem icon(String name, String... lore) {
        return new SkyblockItem(ItemGuard.MENU_ICON_ID, Optional.empty(), name, List.of(lore), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    private boolean held(ItemGuard.Action action, SkyblockItem... items) {
        return game.services().itemGuard().checkAll(List.of(items), action).isPresent();
    }

    @Test void firstCloseWaitsWhileTheFishIsInside() {
        var fish = icon(FISH);
        var other = icon("Other");
        var factory = icon("Continue", "Click to open Chocolate Factory!");
        assertFalse(held(ItemGuard.Action.CLOSE, fish));
        open(LUNCH);
        items(item(12, FISH));
        assertTrue(held(ItemGuard.Action.CLOSE, other, fish));
        // The menu may have changed in between.
        assertFalse(held(ItemGuard.Action.CLOSE, fish));
        assertTrue(held(ItemGuard.Action.MENU, factory));
        assertFalse(held(ItemGuard.Action.MENU, factory));
        assertFalse(held(ItemGuard.Action.MENU, fish));
        game.kernel().settings().set(HoppityFish.HOLD, false);
        assertFalse(held(ItemGuard.Action.CLOSE, fish));
        game.kernel().settings().set(HoppityFish.HOLD, true);
        items(item(3, "Other"));
        assertFalse(held(ItemGuard.Action.CLOSE, other));
    }

    @Test void allMealTitlesAndOneWarningPerClose() {
        for (String title : HoppityEggPatterns.TITLE.examples()) {
            open(title + " (1/1)");
            items(item(1, FISH + " "));
            assertTrue(panel());
            close();
            close();
            String meal = EggMeal.parse(title.split(" ")[1]).label;
            assertEquals("fish_left" + meal, events.getLast());
            assertEquals("Rabbit the Fish left in the " + meal + " egg", game.session().values().get(LINE).orElseThrow());
            assertFalse(panel());
        }
        assertEquals(14, events.size());
        assertTrue(game.alerts().isEmpty());
        open(LUNCH);
        items(item(1, FISH));
        open("Chocolate Factory");
        items(item(1, FISH));
        assertFalse(panel());
        assertEquals(0, mark(1));
        assertEquals("fish_leftLunch", events.getLast());
    }

    @Test void theTitleIsYourChoice() {
        var settings = game.kernel().settings();
        settings.set(HoppityCall.TITLE, true);
        settings.set(HoppityCall.SOUND, true);
        chat(HEADER);
        assertEquals(List.of("title Hoppity is calling", "sound PING"), game.alerts());
    }
}
