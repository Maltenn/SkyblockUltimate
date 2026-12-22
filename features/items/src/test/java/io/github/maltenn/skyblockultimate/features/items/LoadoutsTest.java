package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SetBookTest.item;
import static io.github.maltenn.skyblockultimate.features.items.SetBookTest.menu;
import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.command.CommandCompletions;
import io.github.maltenn.skyblockultimate.api.command.Completion;
import io.github.maltenn.skyblockultimate.api.command.CompletionQuery;
import io.github.maltenn.skyblockultimate.api.command.CompletionSource;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LoadoutsTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private Values values;
    private final Map<String, CompletionSource> commands = new HashMap<>();
    private final List<Map<String, Object>> swaps = new ArrayList<>();

    private void start(boolean completions) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        if (completions) {
            game.kernel().services().register(CommandCompletions.class, (command, source) -> {
                commands.put(command, source);
                return () -> commands.remove(command);
            });
        }
        values = game.session().values();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().equals("loadout.changed")) swaps.add(fields);
        });
        profile("Apple", 1);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void profile(String name, int id) {
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: " + name), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-00000000000" + id), false));
    }

    private void open(Menu menu) {
        game.accept(new Facts.MenuOpened(1, GameText.of(menu.title()), 54));
        contents(menu.items());
    }

    private void contents(List<MenuItem> items) {
        game.accept(new Facts.MenuContents(1, items.stream().map(i -> new SlotItem(i.slot(), i.itemId(),
                i.skyblockId().orElse(null), 1, GameText.of(i.name()), i.lore().stream().map(GameText::of).toList()))
                .toList()));
    }

    private void equip(int n) {
        contents(SetBookTest.recorded().items().stream().map(i -> i.name().equals("Loadout " + n)
                ? new MenuItem(i.slot(), i.itemId(), i.skyblockId(), 1, i.name(),
                        i.lore().stream().filter(s -> !s.equals("Left-click to equip!")).toList()) : i).toList());
    }

    @Test
    void swapRequiresTwoKnownNumbersAndSurvivesRestart() {
        start(false);
        assertEquals(Element.EMPTY, Loadouts.content(values));
        open(SetBookTest.recorded());
        assertEquals(9L, values.get(Loadouts.LOADOUT_KNOWN).orElseThrow());
        assertTrue(values.get(Loadouts.LOADOUT_SLOT).isEmpty());
        equip(3);
        assertEquals(3L, values.get(Loadouts.LOADOUT_SLOT).orElseThrow());
        assertTrue(swaps.isEmpty());
        assertEquals(Ui.card(Ui.row("Loadout", "3 · Golden Dragon", Tone.NEUTRAL)), Loadouts.content(values));
        equip(4);
        equip(4);
        assertEquals(List.of(Map.of("from", 3L, "to", 4L, "pet", "Golden Dragon",
                "label", "Ancient Sorrow Helmet · Golden Dragon")), swaps);
        swaps.clear();
        game.accept(new Facts.MenuClosed(1));
        profile("Banana", 2);
        assertTrue(values.get(Loadouts.LOADOUT_KNOWN).isEmpty());
        profile("Apple", 1);
        assertEquals(4L, values.get(Loadouts.LOADOUT_SLOT).orElseThrow());
        game.services().flush();
        healthy();
        start(false);
        assertEquals(4L, values.get(Loadouts.LOADOUT_SLOT).orElseThrow());
        assertEquals("Golden Dragon", values.get(Loadouts.LOADOUT_PET).orElseThrow());
        game.accept(new Facts.MenuOpened(1, GameText.of("(1/3) Loadouts"), 54));
        equip(3);
        assertTrue(swaps.isEmpty());
        open(menu("wardrobe", 2, item(0, "Necron"), item(36, "Slot 13: Equipped"), item(37, "Slot 14: Locked")));
        assertEquals(2L, values.get(Loadouts.WARDROBE_PAGE).orElseThrow());
        assertEquals(1L, values.get(Loadouts.WARDROBE_KNOWN).orElseThrow());
        assertEquals(Ui.card(Ui.row("Armor set", "13 · Necron", Tone.NEUTRAL),
                Ui.row("Loadout", "3 · Golden Dragon", Tone.NEUTRAL)), Loadouts.content(values));
        game.kernel().settings().set(Loadouts.HUD, false);
        assertEquals(Element.EMPTY, Loadouts.content(values));
    }

    @Test
    void panelAndDecorationsFollowSettingsAndMenuKind() {
        start(true);
        var feature = (Loadouts) commands.get("wd");
        var recorded = SetBookTest.recorded();
        open(recorded);
        game.kernel().settings().set(Loadouts.PANEL_ROWS, 4L);
        var panel = feature.panel(new MenuContents(Optional.of(recorded), List.of()));
        assertTrue(panel.toString().contains("Ancient Sorrow Helmet"));
        assertTrue(panel.toString().contains("+5 more"));
        var registry = game.services().slotOverlays();
        var seven = recorded.item("Loadout 7").orElseThrow();
        assertEquals("7", registry.menuSlotDecoration(seven, recorded).orElseThrow().text().orElseThrow());
        game.kernel().settings().set(Loadouts.FAV_LOADOUTS, "7,junk");
        // SlotOverlayRegistry caches each item until the next menu snapshot or cache tick.
        recorded = SetBookTest.recorded();
        assertEquals(SlotText.GOLD, registry.menuSlotDecoration(seven, recorded).orElseThrow().textRgb());
        assertTrue(registry.menuSlotDecoration(item(15, "Loadout 12 Locked"), recorded).isEmpty());
        assertTrue(registry.menuSlotDecoration(item(16, "Loadout 11", "You must customize this loadout first!"),
                recorded).isEmpty());
        var equipped = item(14, "Loadout 1", "Right-click to edit");
        game.kernel().settings().set(Loadouts.NUMBERS, false);
        assertTrue(registry.menuSlotDecoration(equipped, recorded).orElseThrow().highlight().isPresent());
        game.kernel().settings().set(Loadouts.HIGHLIGHT, false);
        recorded = SetBookTest.recorded();
        assertTrue(registry.menuSlotDecoration(equipped, recorded).isEmpty());
        open(menu("equipment_and_stats", 1, item(0, "Necklace"), item(36, "Slot 2: Equipped")));
        var stats = new Menu("equipment_and_stats", "Your Equipment and Stats", Optional.empty(), 54,
                List.of(item(36, "Slot 5: Equipped")));
        open(stats);
        assertEquals(2L, values.get(Loadouts.EQUIPMENT_SLOT).orElseThrow());
        assertEquals("Necklace", values.get(Loadouts.EQUIPMENT_LABEL).orElseThrow());
        assertEquals(Element.EMPTY, feature.panel(new MenuContents(Optional.of(stats), List.of())));
    }

    @Test
    void wardrobeTakesOnlySetLists() {
        start(true);
        var feature = (Loadouts) commands.get("wd");
        for (String type : List.of("wardrobe", "equipment_and_stats")) {
            var selector = item(36, "Slot 3: Equipped");
            var menu = menu(type, 1, item(0, "Gear"), selector);
            open(menu);
            var contents = new MenuContents(Optional.of(menu), List.of());
            game.kernel().settings().set(Wardrobe.ENABLED, true);
            assertEquals(Element.EMPTY, feature.panel(contents));
            var decoration = feature.decorate(selector, menu).orElseThrow();
            assertEquals("3", decoration.text().orElseThrow());
            assertTrue(decoration.highlight().isPresent());
            game.kernel().settings().set(Wardrobe.ENABLED, false);
            assertNotEquals(Element.EMPTY, feature.panel(contents));
            assertEquals(decoration, feature.decorate(selector, menu).orElseThrow());
        }
    }

    @Test
    void pageSuggestionsAndCrossPagePanel() {
        start(true);
        var source = commands.get("wd");
        assertSame(source, commands.get("wardrobe"));
        var query = new CompletionQuery("wd", 0, "", List.of());
        assertEquals(List.of("1", "2", "3"), source.candidates(query).stream().map(Completion::text).toList());
        game.kernel().settings().set(Loadouts.FAV_ARMOR, "12, junk");
        open(menu("wardrobe", 2, item(0, "Sorrow"), item(36, "Slot 12: Ready")));
        var first = menu("wardrobe", 1, item(0, "Necron"), item(36, "Slot 1: Equipped"),
                item(37, "Slot 2: Empty"), item(38, "Slot 3: Ready"), item(39, "Slot 4: Locked"));
        open(first);
        var pages = source.candidates(query);
        assertEquals("Necron, Empty, Ready +1", pages.getFirst().tooltip().orElseThrow());
        assertTrue(pages.getFirst().boost() > pages.get(1).boost());
        assertTrue(pages.get(1).boost() > pages.get(2).boost());
        assertTrue(source.candidates(new CompletionQuery("wd", 1, "", List.of("2"))).isEmpty());
        game.kernel().settings().set(Wardrobe.ENABLED, false);
        var panel = ((Loadouts) source).panel(new MenuContents(Optional.of(first), List.of())).toString();
        assertTrue(panel.contains("Sorrow") && panel.contains("p2") && panel.contains("/wd 2 opens page 2"));
        game.kernel().settings().set(Loadouts.COMPLETE, false);
        assertTrue(source.candidates(query).isEmpty());
        game.accept(new Facts.Location("mini1", "LOBBY", null, null, null));
        assertTrue(commands.isEmpty());
    }
}
