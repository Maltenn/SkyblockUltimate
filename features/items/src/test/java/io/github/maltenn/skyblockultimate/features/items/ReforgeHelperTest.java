package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.ReforgeHelper.*;
import static io.github.maltenn.skyblockultimate.features.items.ReforgeAdviceTest.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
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

class ReforgeHelperTest {
    private ReplayHarness game;
    private Values values;
    private SkyblockState state;
    private final List<String> events = new ArrayList<>();

    @Test void fortunesKeepTheirNames() {
        assertEquals("+10 Mining Fortune", ReforgeCard.stat("mining_fortune", 10));
        assertEquals("−25 Farming Fortune", ReforgeCard.stat("farming_fortune", -25));
        assertEquals("+5 Foraging Fortune", ReforgeCard.stat("foraging_fortune", 5));
    }

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, new GeneratedModule().modules().stream()
                .map(m -> new ModuleDescriptor(m.id(), m.dependsOn(), m.features().stream()
                        .filter(f -> f.id().value().equals("items.reforge")).toList()))
                .toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        state = game.kernel().services().get(SkyblockState.class);
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listenAll((id, data) -> events.add(id.value()));
    }

    @AfterEach void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void open(String title) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
    }

    private String show(SkyblockItem item, boolean hex) {
        game.accept(new Facts.MenuContents(1, List.of(
                new SlotItem(hex ? 19 : 13, "sword", item.id(), 1, GameText.of(item.name()),
                        item.lore().stream().map(GameText::of).toList()),
                new SlotItem(hex ? 48 : 22, "button", null, 1, GameText.of("Button"),
                        List.of(GameText.of("2,500 Coins"), GameText.of("Click to reforge!"))),
                new SlotItem(35, "stone", null, 1, GameText.of("DRAGON CLAW"), List.of()))));
        var panels = game.services().menuPanels();
        panels.update(new MenuContents(state.menu(), List.of(item)), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(500, 500);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    private boolean marked(int slot) {
        var menu = state.menu().orElseThrow();
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu).isPresent();
    }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }

    @Test void registrationAndRequirements() {
        var descriptor = new GeneratedModule().modules().stream().flatMap(m -> m.features().stream())
                .filter(f -> f.id().value().equals("items.reforge")).findFirst().orElseThrow();
        assertTrue(descriptor.enabledByDefault());
        assertEquals(8, descriptor.settings().get().size());
        open("Reforge Item");
        show(sword(""), false);
        assertEquals("Fabled", values.get(BEST).orElseThrow());
        var level = values.publish(MINING);
        level.set(5L);
        String card = show(sword(""), false);
        assertTrue(card.contains("Mining 22 required"), card);
        assertEquals("Spicy", values.get(BEST).orElseThrow());
        game.kernel().settings().set(PANEL, false);
        assertFalse(show(sword(""), false).contains("Target"));
        level.close();
    }

    @Test void hoverAndRoll() {
        var tools = game.services().tooltips();
        assertTrue(tools.lines(sword("gentle")).getFirst().text().contains("Gentle → Fabled +45 Strength, +40 Crit Damage"));
        var held = tools.lines(sword(""), true);
        assertEquals(2, held.size(), "one line, and one more with Shift: " + held);
        assertTrue(held.getLast().text().matches(".* · Mining 22 · stone · or \\S+, \\S+"), held.getLast().text());
        assertFalse(held.getLast().text().contains("Strength"), "the stats stand in the first line already");
        assertTrue(tools.lines(pet()).isEmpty());
        open("Anvil");
        assertFalse(show(sword("gentle"), false).contains("Target"));
        open("Reforge Item");
        String card = show(sword("gentle"), false);
        assertTrue(card.contains("~9 rolls"), card);
        assertEquals(9.0, values.get(EXPECTED).orElseThrow());
        chat(ReforgePatterns.APPLIED.examples().getFirst());
        ReforgePatterns.WAIT.examples().forEach(this::chat);
        assertEquals(0, values.get(ROLLS).orElseThrow());
        chat(ReforgePatterns.ROLLED.examples().getFirst());
        assertEquals(1, values.get(ROLLS).orElseThrow());
        assertEquals(2500.0, values.get(SPENT).orElseThrow());
        show(sword("spicy"), false);
        assertTrue(marked(13));
        show(sword("spicy"), false);
        assertEquals(1, Collections.frequency(events, "reforge.target_reached"));
        game.accept(new Facts.MenuClosed(1));
        assertTrue(values.get(ITEM).isEmpty());
        assertTrue(values.get(BEST).isEmpty());
        chat(ReforgePatterns.ROLLED.examples().getFirst());
        assertEquals(1, values.get(ROLLS).orElseThrow());
        assertEquals(1, Collections.frequency(events, "reforge.rolled"));
        open("Reforge Item");
        show(item("SECOND", "", "RARE SWORD"), false);
        assertEquals(0, values.get(ROLLS).orElseThrow());
    }

    @Test void hoverFollowsSettingsAndMiningOnTheSameStack() {
        var tools = game.services().tooltips();
        var stack = sword("gentle");
        var first = tools.lines(stack);
        assertTrue(first.getFirst().text().contains("Fabled"));
        assertEquals(first, tools.lines(stack));
        assertEquals(2, tools.lines(stack, true).size());
        assertEquals(1, tools.lines(stack, false).size());
        var level = values.publish(MINING);
        level.set(5L);
        assertTrue(tools.lines(stack).getFirst().text().contains("Spicy"));
        level.close();
        assertEquals(first, tools.lines(stack));
        game.kernel().settings().set(FOCUS, "ehp");
        assertNotEquals(first, tools.lines(stack));
        game.kernel().settings().set(TOOLTIP, false);
        assertTrue(tools.lines(stack).isEmpty());
    }

    @Test void warningAndHex() {
        open("Reforge Item");
        var card = show(sword("fabled"), false);
        assertTrue(card.contains("Rolling replaces the stone reforge Fabled"), card);
        assertTrue(marked(22));
        show(sword("fabled"), false);
        assertEquals(1, Collections.frequency(events, "reforge.stone_overwrite"));
        game.kernel().settings().set(TARGET, "FaBlEd");
        open("The Hex ➜ Reforges");
        show(sword("gentle"), true);
        assertTrue(marked(35));
        assertFalse(marked(48));
        assertTrue(values.get(EXPECTED).isEmpty());
        game.kernel().settings().set(TARGET, "Withered");
        show(sword("gentle"), true);
        assertFalse(marked(35));
    }

    /** The rows that answer a click, from the top. */
    private List<PanelPart> rows() {
        var panels = game.services().menuPanels();
        var found = new LinkedHashSet<PanelPart>();
        for (int y = 0; y < 300; y++) panels.partAt(20, y).ifPresent(found::add);
        return List.copyOf(found);
    }

    @Test void aClickAimsForAReforgeOfThisItem() {
        open("Reforge Item");
        assertTrue(show(sword(""), false).contains("Click one to aim for it"));
        String first = target(sword(""));
        rows().get(2).local().orElseThrow().run();
        String second = target(sword(""));
        assertNotEquals(first, second);
        assertFalse(show(sword(""), false).contains("Click one"));
        game.kernel().settings().set(TARGET, "epic");
        assertEquals(second, target(sword("")), "the click wins for this item");
        assertTrue(target(item("SECOND", "", "RARE SWORD")).startsWith("Epic"));
        target(sword(""));
        rows().get(2).local().orElseThrow().run();
        assertTrue(target(sword("")).startsWith("Epic"), "again takes it back");
    }

    private String target(SkyblockItem item) {
        String card = show(item, false);
        int at = card.indexOf("You want");
        assertTrue(at >= 0, card);
        return card.substring(at + 8).replaceFirst("^\\.+", "");
    }

    /** Turning the built-in alert off is what a player with an own rule for it does. */
    @Test void overwriteStillFiresForOwnRulesWithTheWarningOff() {
        game.kernel().settings().set(WARN, false);
        open("Reforge Item");
        assertFalse(show(sword("fabled"), false).contains("rolling replaces"));
        assertFalse(marked(22));
        assertEquals(1, Collections.frequency(events, "reforge.stone_overwrite"));
    }

    private static final String ANCIENT = "Strength: +65 (+25); Crit Damage: +54% (+24%)";

    @Test void aStoneThatFitsIsNoReasonToRoll() {
        var boots = ReforgeVerdictTest.piece("POWER_WITHER_BOOTS", "Ancient", "LEGENDARY DUNGEON BOOTS", ANCIENT);
        game.prices().name("PRECURSOR_GEAR", "Precursor Gear").bazaar("PRECURSOR_GEAR", 420_000, 400_000);
        open("Reforge Item");
        String card = show(boots, false);
        assertTrue(card.contains("Rolling replaces the stone reforge Ancient (~420k)"), card);
        assertTrue(card.contains("Good for damage"), card);
        for (String word : List.of("You want", "Fierce", "Click one", "rolls")) assertFalse(card.contains(word), card);
        assertEquals("Ancient", values.get(BEST).orElseThrow());
        assertEquals(0, Collections.frequency(events, "reforge.target_reached"));
        game.kernel().settings().set(FOCUS, "crit_damage");
        assertFalse(show(boots, false).contains("You want"));
    }

    @Test void noCoinsForStonesWithoutAMarket() {
        var boots = ReforgeVerdictTest.piece("POWER_WITHER_BOOTS", "Ancient", "LEGENDARY DUNGEON BOOTS", ANCIENT);
        var fierce = ReforgeVerdictTest.piece("POWER_WITHER_HELMET", "Fierce", "LEGENDARY DUNGEON HELMET",
                "Strength: +50 (+10); Crit Damage: +48% (+18%)");
        game.prices().name("PRECURSOR_GEAR", "Precursor Gear").bazaar("PRECURSOR_GEAR", 420_000, 400_000)
                .valuation(io.github.maltenn.skyblockultimate.api.price.Valuation.NPC);
        open("Reforge Item");
        assertFalse(show(boots, false).contains("420k"));
        var tools = game.services().tooltips();
        assertTrue(tools.lines(fierce, true).toString().contains("from Necron"), tools.lines(fierce, true).toString());
        values.publish(SackStock.STOCK).set(new SackStock(List.of(
                new SackStock.Entry("Precursor Gear", Optional.of("PRECURSOR_GEAR"), 2, true, 0))));
        assertTrue(tools.lines(fierce, true).toString().contains("2 in sacks"));
        assertFalse(tools.lines(fierce, true).toString().contains("420"));
    }

    @Test void theCatacombsLevelComesFromWhatIsWorn() {
        var tools = game.services().tooltips();
        var fierce = ReforgeVerdictTest.piece("POWER_WITHER_HELMET", "Fierce", "LEGENDARY DUNGEON HELMET",
                "Strength: +50 (+10); Crit Damage: +48% (+18%)");
        assertTrue(tools.lines(fierce).getFirst().text().contains("per Catacombs level"));
        var boots = values.publish(SkyblockValues.ARMOR_BOOTS);
        boots.set(ReforgeVerdictTest.piece("POWER_WITHER_BOOTS", "Ancient", "LEGENDARY DUNGEON BOOTS", ANCIENT));
        assertEquals("Reforge: Fierce → Ancient +15 Strength, +6 Crit Damage", tools.lines(fierce).getFirst().text());
        game.warp("mini2", "combat_1", "Apple", "00000000-0000-0000-0000-000000000001");
        assertEquals("Reforge: Fierce → Ancient +15 Strength, +6 Crit Damage", tools.lines(fierce).getFirst().text());
        boots.close();
    }
}
