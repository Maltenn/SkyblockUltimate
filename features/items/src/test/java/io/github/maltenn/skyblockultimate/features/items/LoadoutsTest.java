package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SetBookTest.item;
import static io.github.maltenn.skyblockultimate.features.items.SetBookTest.menu;
import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.CommandCompletions;
import io.github.maltenn.skyblockultimate.api.command.Completion;
import io.github.maltenn.skyblockultimate.api.command.CompletionQuery;
import io.github.maltenn.skyblockultimate.api.command.CompletionSource;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.item.MenuClick;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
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
    private Instant now = Instant.EPOCH;
    private Values values;
    private Loadouts loadouts;
    private Wardrobe wardrobe;
    private final Map<String, CompletionSource> commands = new HashMap<>();
    private final List<Map<String, Object>> swaps = new ArrayList<>();

    private void start(boolean completions) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().stream().map(this::watched).toArray(ModuleDescriptor[]::new));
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

    /** The same modules, with the two features at hand. */
    private ModuleDescriptor watched(ModuleDescriptor module) {
        return new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream().map(f -> switch (f.id().value()) {
            case "items.loadouts" -> new FeatureDescriptor(f.id(), f.scope(), f.rating(), f.enabledByDefault(), () -> loadouts = new Loadouts());
            case "items.wardrobe" -> new FeatureDescriptor(f.id(), f.scope(), f.rating(), f.enabledByDefault(), () -> wardrobe = new Wardrobe());
            default -> f;
        }).toList());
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
        contents(1, items);
    }

    private void contents(int window, List<MenuItem> items) {
        game.accept(new Facts.MenuContents(window, items.stream().map(i -> new SlotItem(i.slot(), i.itemId(),
                i.skyblockId().orElse(null), 1, GameText.of(i.name()), i.lore().stream().map(GameText::of).toList()))
                .toList()));
    }

    private void confirm(String name) {
        String line = "You equipped " + name + "!";
        game.accept(new Facts.Chat(new GameText(line, "§a" + line), false));
    }

    @Test
    void recordedSwapSurvivesReadyIconsReopenWarpAndFeatureRestart() {
        start(false);
        var list = SetBookTest.recorded();
        open(list);
        confirm("Loadout 1");
        game.kernel().events().post(new MenuClick(15, 0, 0));
        now = Instant.ofEpochMilli(110);
        game.accept(new Facts.MenuClosed(1));
        game.accept(new Facts.MenuOpened(2, GameText.of(list.title()), 54));
        now = Instant.ofEpochMilli(150);
        confirm("Loadout 2");
        contents(2, list.items());
        game.accept(new Facts.MenuClosed(2));
        open(list);
        assertEquals(2L, values.get(Loadouts.LOADOUT_SLOT).orElseThrow());
        assertEquals("Scatha", values.get(Loadouts.LOADOUT_PET).orElseThrow());
        assertTrue(loadouts.panel(new MenuContents(Optional.of(list), List.of())).toString().contains("2 ✓"));
        var marks = game.services().slotOverlays();
        assertTrue(marks.menuSlotDecoration(list.item(15).orElseThrow(), list).orElseThrow().highlight().isPresent());
        assertTrue(marks.menuSlotDecoration(list.item(14).orElseThrow(), list).orElseThrow().highlight().isEmpty());
        game.accept(new Facts.MenuClosed(1));
        confirm("Loadout 2");
        game.warp("mini2", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        assertEquals(2L, values.get(Loadouts.LOADOUT_SLOT).orElseThrow());
        enable("items.loadouts", false);
        confirm("Loadout 3");
        assertTrue(values.get(Loadouts.LOADOUT_SLOT).isEmpty());
        enable("items.loadouts", true);
        assertEquals(2L, values.get(Loadouts.LOADOUT_SLOT).orElseThrow());
        profile("Banana", 2);
        assertTrue(values.get(Loadouts.LOADOUT_SLOT).isEmpty());
        confirm("Loadout 3");
        profile("Apple", 1);
        assertEquals(2L, values.get(Loadouts.LOADOUT_SLOT).orElseThrow());
        profile("Banana", 2);
        assertEquals(3L, values.get(Loadouts.LOADOUT_SLOT).orElseThrow());
        assertEquals(List.of(Map.of("from", 1L, "to", 2L, "pet", "Scatha",
                "label", "Jaded Helmet of Divan · Scatha")), swaps);
    }

    @Test
    void chatAloneSurvivesRestartAndDetailsArriveSilently() {
        start(false);
        game.accept(new Facts.Chat(GameText.of("You equipped Loadout 1!"), true));
        assertTrue(values.get(Loadouts.LOADOUT_SLOT).isEmpty());
        confirm("Loadout 2");
        assertEquals(2L, values.get(Loadouts.LOADOUT_SLOT).orElseThrow());
        assertTrue(values.get(Loadouts.LOADOUT_LABEL).isEmpty());
        assertTrue(values.get(Loadouts.LOADOUT_PET).isEmpty());
        game.services().flush();
        healthy();
        start(false);
        assertEquals(2L, values.get(Loadouts.LOADOUT_SLOT).orElseThrow());
        open(menu("loadouts", 1, item(15, "Loadout 2", "Helmet: Empty", "Pet: [Lvl 100] Scatha ✦",
                "Left-click to equip!", "Right-click to edit")));
        assertEquals("Scatha", values.get(Loadouts.LOADOUT_LABEL).orElseThrow());
        assertEquals("Scatha", values.get(Loadouts.LOADOUT_PET).orElseThrow());
        assertTrue(swaps.isEmpty());
        confirm("Loadout 3");
        assertEquals(1, swaps.size());
        contents(List.of(item(16, "Loadout 3 Locked")));
        assertTrue(values.get(Loadouts.LOADOUT_SLOT).isEmpty());
        confirm("Loadout 2");
        contents(List.of(item(15, "Loadout 2", "You must customize this loadout first!")));
        assertTrue(values.get(Loadouts.LOADOUT_SLOT).isEmpty());
        assertEquals(1, swaps.size());
    }

    @Test
    void renamedNeedsTheExactRecentLeftClickEvenAcrossClose() {
        start(false);
        open(menu("loadouts", 2, item(15, "Mining", "Left-click to equip!", "Right-click to edit"),
                item(16, "an Implosion Belt", "Left-click to equip!", "Right-click to edit")));
        confirm("Mining");
        game.kernel().events().post(new MenuClick(16, 0, 0));
        confirm("an Implosion Belt");
        game.kernel().events().post(new MenuClick(15, 1, 0));
        confirm("Mining");
        game.kernel().events().post(new MenuClick(15, 0, 0));
        confirm("mining");
        now = Instant.ofEpochMilli(2001);
        confirm("Mining");
        assertTrue(values.get(Loadouts.LOADOUT_SLOT).isEmpty());
        game.kernel().events().post(new MenuClick(15, 0, 2001));
        game.accept(new Facts.MenuClosed(1));
        now = Instant.ofEpochMilli(4001);
        confirm("Mining");
        assertEquals(14L, values.get(Loadouts.LOADOUT_SLOT).orElseThrow());
        assertTrue(swaps.isEmpty());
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
        assertEquals(Ui.card(Ui.row("Last loadout", "3 · Golden Dragon", Tone.NEUTRAL)), Loadouts.content(values));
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
        assertEquals(2L, values.get(Wardrobe.PAGE).orElseThrow());
        assertEquals(1L, values.get(Wardrobe.KNOWN).orElseThrow());
        assertEquals(Ui.card(Ui.row("Armor set", "13 · Necron", Tone.NEUTRAL),
                Ui.row("Last loadout", "3 · Golden Dragon", Tone.NEUTRAL)), Loadouts.content(values));
    }

    @Test
    void panelAndDecorationsFollowSettingsAndMenuKind() {
        start(true);
        var feature = loadouts;
        var recorded = SetBookTest.recorded();
        open(recorded);
        game.kernel().settings().set(Loadouts.PANEL_ROWS, 4L);
        var panel = feature.panel(new MenuContents(Optional.of(recorded), List.of()));
        assertTrue(panel.toString().contains("Ancient Sorrow · Golden Dragon"));
        assertEquals("Ancient Burning Crimson · Scatha", Loadouts.brief("Ancient Burning Crimson Helmet ✪✪✪✪➎ · Scatha"));
        assertEquals("Wise Wither Goggles", Loadouts.brief("Wise Wither Goggles ✪✪✪✪✪ ✦"));
        assertTrue(panel.toString().contains("+5 more"));
        confirm("Loadout 7");
        assertTrue(feature.panel(new MenuContents(Optional.of(recorded), List.of())).toString().contains("7 ✓"));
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
        contents(List.of(equipped));
        game.kernel().settings().set(Loadouts.NUMBERS, false);
        assertTrue(registry.menuSlotDecoration(equipped, recorded).orElseThrow().highlight().isPresent());
        game.kernel().settings().set(Loadouts.HIGHLIGHT, false);
        recorded = SetBookTest.recorded();
        assertTrue(registry.menuSlotDecoration(equipped, recorded).isEmpty());
        open(menu("equipment_and_stats", 1, item(0, "Necklace"), item(36, "Slot 2: Equipped")));
        var stats = new Menu("equipment_and_stats", "Your Equipment and Stats", Optional.empty(), 54,
                List.of(item(36, "Slot 5: Equipped")));
        open(stats);
        assertEquals(2L, values.get(Wardrobe.EQUIPMENT_SLOT).orElseThrow());
        assertEquals("Necklace", values.get(Wardrobe.EQUIPMENT_LABEL).orElseThrow());
        assertEquals(Element.EMPTY, feature.panel(new MenuContents(Optional.of(stats), List.of())));
    }

    private void enable(String feature, boolean on) {
        game.kernel().settings().set(Setting.toggle(feature + ".enabled", true), on);
        game.kernel().features().refresh();
    }

    /** Two menus, two features: each numbers and lists its own sets only, whichever of them is on. */
    @Test
    void neitherShowsTheSetsOfTheOtherMenu() {
        start(true);
        var registry = game.services().slotOverlays();
        for (String type : List.of("wardrobe", "equipment_and_stats")) {
            enable("items.loadouts", true);
            var selector = item(36, "Slot 3: Equipped");
            var menu = menu(type, 1, item(0, "Gear", "Health: +5"), selector);
            open(menu);
            var contents = new MenuContents(Optional.of(menu), List.of());
            assertEquals(Element.EMPTY, loadouts.panel(contents));
            enable("items.loadouts", false);
            var decoration = registry.menuSlotDecoration(selector, menu(type, 1, menu.items().toArray(MenuItem[]::new))).orElseThrow();
            assertEquals("3", decoration.text().orElseThrow());
            assertTrue(decoration.highlight().isPresent());
            assertEquals(3L, values.get(type.equals("wardrobe") ? Wardrobe.SLOT : Wardrobe.EQUIPMENT_SLOT).orElseThrow());
            enable("items.loadouts", true);
            enable("items.wardrobe", false);
            assertTrue(registry.menuSlotDecoration(selector, menu(type, 1, menu.items().toArray(MenuItem[]::new))).isEmpty());
            assertEquals(Element.EMPTY, loadouts.panel(contents));
            enable("items.wardrobe", true);
        }
        enable("items.wardrobe", false);
        var recorded = SetBookTest.recorded();
        open(recorded);
        assertNotEquals(Element.EMPTY, loadouts.panel(new MenuContents(Optional.of(recorded), List.of())));
        assertEquals("7", registry.menuSlotDecoration(recorded.item("Loadout 7").orElseThrow(), recorded)
                .orElseThrow().text().orElseThrow());
    }

    /** Before the two were kept apart, Loadouts stored the armor sets of the profile too. */
    @Test
    void armorSetsStoredUnderLoadoutsAreNotForgotten() {
        start(false);
        var old = new SetBook();
        old.read(SetBook.Kind.ARMOR, menu("wardrobe", 2, item(0, "Necron"), item(36, "Slot 13: Equipped")));
        enable("items.loadouts", false);
        enable("items.wardrobe", false);
        profile("Banana", 2);
        // Banana's file as the version before wrote it.
        game.services().trackers().tracker(Id.of("items.loadouts")).setLabel("sets", old.save());
        assertTrue(values.get(Wardrobe.SLOT).isEmpty());
        enable("items.wardrobe", true);
        assertEquals(13L, values.get(Wardrobe.SLOT).orElseThrow());
        assertEquals("Necron", values.get(Wardrobe.LABEL).orElseThrow());
    }

    @Test
    void pageSuggestionsAndCrossPagePanel() {
        start(true);
        var source = commands.get("wd");
        assertSame(source, commands.get("wardrobe"));
        var query = new CompletionQuery("wd", 0, "", List.of());
        assertEquals(List.of("1", "2", "3"), source.candidates(query).stream().map(Completion::text).toList());
        game.kernel().settings().set(Wardrobe.FAV_ARMOR, "12, junk");
        open(menu("wardrobe", 2, item(0, "Sorrow"), item(36, "Slot 12: Ready")));
        var first = menu("wardrobe", 1, item(0, "Necron"), item(36, "Slot 1: Equipped"),
                item(37, "Slot 2: Empty"), item(38, "Slot 3: Ready"), item(39, "Slot 4: Locked"));
        open(first);
        var pages = source.candidates(query);
        assertEquals("Necron, Empty, Ready +1", pages.getFirst().tooltip().orElseThrow());
        assertTrue(pages.getFirst().boost() > pages.get(1).boost());
        assertTrue(pages.get(1).boost() > pages.get(2).boost());
        assertTrue(source.candidates(new CompletionQuery("wd", 1, "", List.of("2"))).isEmpty());
        game.kernel().settings().set(Wardrobe.COMPLETE, false);
        assertTrue(source.candidates(query).isEmpty());
        game.accept(new Facts.Location("mini1", "LOBBY", null, null, null));
        assertTrue(commands.isEmpty());
    }
}
