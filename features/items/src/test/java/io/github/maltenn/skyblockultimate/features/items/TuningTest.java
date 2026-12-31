package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SetBookTest.item;
import static io.github.maltenn.skyblockultimate.features.items.TuningReadingTest.*;
import static io.github.maltenn.skyblockultimate.features.items.TuningOverview.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class TuningTest {
    private ReplayHarness game;
    private Values values;
    private final List<Map<String, Object>> changes = new ArrayList<>();
    private final List<Map<String, Object>> selections = new ArrayList<>();

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().equals("items.tuning_changed")) changes.add(fields);
            if (id.value().equals("items.tuning_template_selected")) selections.add(fields);
        });
        profile("Apple", 1);
    }

    @AfterEach void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void profile(String name, int id) {
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: " + name), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-00000000000" + id), false));
    }

    private void open(Menu menu) {
        game.accept(new Facts.MenuOpened(1, GameText.of(menu.title()), 54));
        game.accept(new Facts.MenuContents(1, menu.items().stream().map(i -> new SlotItem(i.slot(), i.itemId(),
                null, 1, GameText.of(i.name()), i.lore().stream().map(GameText::of).toList())).toList()));
    }

    private Menu current() {
        return game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    private Optional<SlotDecoration> overlay(int slot) {
        return game.services().slotOverlays().menuSlotDecoration(current().item(slot).orElseThrow(), current());
    }

    private String draw(int slot) {
        var panels = game.services().menuPanels();
        var layout = new ElementLayout(new FixedWidthMeasurer());
        var canvas = new TextCanvas(420, 360);
        if (slot >= 0) {
            panels.hover(current(), current().item(slot).orElseThrow(), false, Themes.MODERN, layout);
            panels.hoverDrawList().replay(canvas);
        } else {
            panels.update(new MenuContents(Optional.of(current()), List.of()), Themes.MODERN, layout);
            panels.drawList().replay(canvas);
        }
        return canvas.toString();
    }

    private static MenuItem load(int slot) {
        return item(slot, "Load", "You are loading:", "Strength: 0", "", "Currently selected!");
    }

    @Test void valuesAndChanges() {
        open(stats(strength(34), summary(3), load(13)));
        assertEquals(34L, values.get(ASSIGNED).orElseThrow());
        assertEquals(3L, values.get(UNSPENT).orElseThrow());
        assertTrue(values.get(EXACT).orElseThrow());
        assertEquals("+68 ❁ Strength", values.get(BONUS).orElseThrow());
        assertEquals("Strength", values.get(TOP).orElseThrow());
        assertEquals(1L, values.get(TEMPLATES).orElseThrow());
        assertEquals(13L, values.get(SELECTED).orElseThrow());
        assertTrue(changes.isEmpty());
        assertTrue(selections.isEmpty());
        game.accept(new Facts.MenuClosed(1));
        open(stats(strength(35), load(14)));
        assertEquals(List.of(Map.of("stat", "strength", "before", 34L, "after", 35L, "delta", 1L)), changes);
        assertEquals(List.of(Map.of("slot", 14L, "previous", 13L)), selections);
        assertTrue(values.get(UNSPENT).isEmpty());
    }

    @Test void estimatesAndStaleness() {
        open(stats(strength(34)));
        values.publish(ValueKey.of("accessory.tuning_points", Long.class)).set(40L);
        assertEquals(6L, values.get(UNSPENT).orElseThrow());
        assertFalse(values.get(EXACT).orElseThrow());
        assertTrue(draw(-1).contains("~6 unspent"));
        values.publish(ValueKey.of("accessory.tuning_stale", Boolean.class)).set(true);
        assertTrue(values.get(STALE).orElseThrow());
        assertTrue(values.get(UNSPENT).isEmpty());
        assertTrue(draw(-1).contains("Points changed"));
        open(stats(strength(35)));
        assertFalse(values.get(STALE).orElseThrow());
    }

    @Test void cardsAndSettings() {
        open(stats(strength(34), summary(3), load(13), item(14, "Load", "You are loading:", "Health: unknown")));
        String text = draw(-1);
        assertTrue(text.contains("Strength") && text.contains("34 points · +68"), text);
        assertTrue(text.contains("3 unspent") && text.contains("sneak adds 10"), text);
        assertTrue(draw(13).contains("34 → 0"));
        assertTrue(draw(14).contains("Points not shown here"));
        assertFalse(draw(10).contains("Template"));
        game.kernel().settings().set(PANEL, false);
        game.kernel().settings().set(HOVER, false);
        assertFalse(draw(-1).contains("Strength"));
        assertFalse(draw(13).contains("Template"));
        game.kernel().settings().set(PANEL, true);
        open(new Menu("unknown", "Other", Optional.empty(), 54, List.of(strength(34))));
        assertFalse(draw(-1).contains("Strength"));
    }

    @Test void slotLabelsKeepBothCounts() {
        open(stats(strength(34), summary(3), load(13)));
        assertEquals(Optional.of(SlotDecoration.text("34", SlotText.WHITE)), overlay(10));
        assertEquals(Optional.of(SlotDecoration.text("3", SlotText.GOLD)), overlay(11));
        assertEquals(Optional.of(SlotDecoration.highlight(SELECTED_TINT)), overlay(13));
        game.kernel().settings().set(HIGHLIGHT, false);
        assertTrue(overlay(13).isEmpty());
        open(maxwell(summary(3)));
        assertEquals(Optional.of(SlotDecoration.text("3", SlotText.GOLD)), overlay(11));
        assertFalse(draw(-1).contains("Strength"), "Power Stones have this side");
        game.kernel().settings().set(PowerStones.PANEL, false);
        open(maxwell(summary(3)));
        assertTrue(draw(-1).contains("Strength"));
        open(maxwell(summary(0)));
        assertEquals(Optional.of(SlotDecoration.text("34", SlotText.WHITE)), overlay(11));
        open(maxwell(summary(1234)));
        assertEquals(Optional.of(SlotDecoration.text("999+", SlotText.GOLD)), overlay(11));
        game.kernel().settings().set(BUTTON_TEXT, false);
        assertTrue(overlay(11).isEmpty());
    }

    @Test void earlySummaryPreservesSavedSplit() {
        open(stats(strength(34), summary(3), load(13)));
        game.accept(new Facts.MenuClosed(1));
        profile("Pear", 2);
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Apple"), false));
        open(maxwell(item(12, "Icon", "Your tuning:", "+34❁ Strength"), summary(4)));
        assertEquals("~+34 ❁ Strength", values.get(BONUS).orElseThrow());
        profile("Apple", 1);
        assertEquals("+68 ❁ Strength", values.get(BONUS).orElseThrow());
        assertEquals(34L, values.get(ASSIGNED).orElseThrow());
        assertEquals(4L, values.get(UNSPENT).orElseThrow());
        assertEquals(13L, values.get(SELECTED).orElseThrow());
    }

    @Test void everydayCountAndThreshold() {
        open(stats(strength(34)));
        var free = values.publish(ValueKey.of("accessory.tuning_unassigned", Long.class));
        free.set(2L);
        values.publish(ValueKey.of("accessory.tuning_exact", Boolean.class)).set(true);
        assertEquals(2L, values.get(UNSPENT).orElseThrow());
        assertTrue(values.get(EXACT).orElseThrow());
        free.set(0L);
        values.publish(ValueKey.of("accessory.mp_to_next_point", Long.class)).set(7L);
        assertTrue(draw(-1).contains("Next point in 7 AP"));
        open(maxwell(summary(3)));
        assertEquals(3L, values.get(UNSPENT).orElseThrow());
    }

    @Test void profilesAndHud() {
        assertEquals(Element.EMPTY, content(values));
        open(stats(strength(34), summary(3), load(13)));
        assertTrue(content(values).toString().contains("Tuning"));
        assertTrue(content(values).toString().contains("text=Strength") && content(values).toString().contains("text=+68"));
        game.accept(new Facts.MenuClosed(1));
        profile("Pear", 2);
        assertTrue(values.get(ASSIGNED).isEmpty());
        assertTrue(values.get(UNSPENT).isEmpty());
        assertTrue(values.get(BONUS).isEmpty());
        open(stats(strength(10), load(14)));
        game.accept(new Facts.MenuClosed(1));
        profile("Apple", 1);
        assertEquals(34L, values.get(ASSIGNED).orElseThrow());
        assertEquals(3L, values.get(UNSPENT).orElseThrow());
        open(stats(strength(36), load(15)));
        assertTrue(changes.isEmpty());
        assertTrue(selections.isEmpty());
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "rift", null));
        assertEquals(Element.EMPTY, content(values));
    }

    /** Marc's recording: the first loadout uses template 2, and its own page says what that gives. */
    @Test void loadoutsSayWhatTheirTemplateGives() {
        var icon = item(14, "Loadout 1", "Power Stone: Itchy", "Tuning Template Slot: 2", "Favored Bait: None", "",
                "Left-click to equip!");
        var list = new Menu("loadouts", "(1/3) Loadouts", Optional.of("1/3"), 54, List.of(icon,
                item(15, "Loadout 2", "Tuning Template Slot: None"),
                item(36, "Stats Tuning", "Your Tuning Points: 167", "", "Your tuning:", "+50.1 Attack Speed", "", "Click to view!")));
        open(list);
        assertEquals("~+50.1 Attack Speed", values.get(BONUS).orElseThrow());
        assertTrue(lines(14).isEmpty());
        open(new Menu("unknown", "Loadout 1", Optional.empty(), 54, List.of(item(33, "Stats Tuning Slot",
                "Current: #2", "", "Stats:", "+334 Intelligence", "", "Left-click to change!"))));
        open(list);
        assertEquals(List.of("  +334 Intelligence"), lines(14));
        assertTrue(lines(15).isEmpty());
        profile("Banana", 2);
        assertTrue(lines(14).isEmpty());
        profile("Apple", 1);
        assertEquals(List.of("  +334 Intelligence"), lines(14));
    }

    @Test void reopenedLoadoutsReplacesTheCurrentSplit() {
        open(SetBookTest.menu("loadouts", 1, item(36, "Stats Tuning", "Your tuning:", "+50.1 Attack Speed")));
        assertEquals("~+50.1 Attack Speed", values.get(BONUS).orElseThrow());
        game.accept(new Facts.MenuClosed(1));
        game.accept(new Facts.MenuOpened(2, GameText.of("(1/3) Loadouts"), 54));
        game.accept(new Facts.Chat(GameText.of("You equipped Loadout 2!"), false));
        game.accept(new Facts.MenuContents(2, List.of(new SlotItem(36, "minecraft:stone", null, 1,
                GameText.of("Stats Tuning"), List.of(GameText.of("Your tuning:"), GameText.of("+334 Intelligence"))))));
        assertEquals("~+334 Intelligence", values.get(BONUS).orElseThrow());
    }

    private List<String> lines(int slot) {
        return game.services().tooltips().menuLines(current(), current().item(slot).orElseThrow()).stream()
                .map(line -> line.line().text()).toList();
    }

    @Test void anotherTemplateReplacesTheOldSplit() {
        open(stats(strength(34)));
        assertEquals("+68 ❁ Strength", values.get(BONUS).orElseThrow());
        open(maxwell(item(20, "Stats Tuning", "Your tuning:", "+68 Strength")));
        assertEquals("+68 ❁ Strength", values.get(BONUS).orElseThrow());
        open(maxwell(item(20, "Stats Tuning", "Your tuning:", "+50.1 Attack Speed")));
        assertEquals("~+50.1 Attack Speed", values.get(BONUS).orElseThrow());
    }

    @Test void aWarpKeepsTheSplitAndSaysNothing() {
        open(stats(strength(34), summary(3), load(13)));
        game.accept(new Facts.MenuClosed(1));
        game.warp("mini2", "garden", "Apple", "00000000-0000-0000-0000-000000000001");
        assertEquals(34L, values.get(ASSIGNED).orElseThrow());
        assertEquals(3L, values.get(UNSPENT).orElseThrow());
        assertEquals("+68 ❁ Strength", values.get(BONUS).orElseThrow());
        open(stats(strength(40), summary(0), load(14)));
        assertTrue(changes.isEmpty(), "the first reading after a warp is only compared with later ones");
        assertTrue(selections.isEmpty());
        open(stats(strength(41), summary(0), load(14)));
        assertEquals(1, changes.size());
    }

    @Test void nothingSpentYet() {
        open(stats(item(10, "❁ Strength", "Stat has: 0 points", "You have: 1,347 + 0 ❁"), summary(9)));
        assertEquals(0L, values.get(ASSIGNED).orElseThrow());
        assertEquals(9L, values.get(UNSPENT).orElseThrow());
        assertTrue(values.get(TOP).isEmpty());
        assertTrue(values.get(BONUS).isEmpty());
        String text = draw(-1);
        assertTrue(text.contains("9 unspent") && text.contains("0/9"), text);
        assertFalse(text.contains("0 pts"), text);
    }

    @Test void allSpentAndMoreThanTheTotal() {
        open(stats(strength(34), summary(0)));
        assertTrue(draw(-1).contains("All spent"));
        // The total is older than the split: the free points are unknown, never negative.
        values.publish(ValueKey.of("accessory.tuning_points", Long.class)).set(30L);
        assertEquals(0L, values.get(UNSPENT).orElseThrow());
        assertFalse(values.get(EXACT).orElseThrow());
        assertTrue(draw(-1).contains("~All spent"));
    }

    @Test void aMenuWithoutItemsChangesNothing() {
        open(stats(strength(34), summary(3)));
        open(stats());
        assertEquals(34L, values.get(ASSIGNED).orElseThrow());
        assertFalse(draw(-1).contains("Strength"));
        assertTrue(changes.isEmpty());
    }
}
