package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.io.TempDir;

class VisitorLogTest {
    private static final String PROFILE = "Profile ID: 12345678-1234-1234-1234-123456789ab";
    private final List<Map<String, Object>> events = new ArrayList<>();
    private ReplayHarness game;
    private Instant now = Instant.EPOCH;
    private Values values;
    private SkyblockState state;

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var features = module.features().stream()
                .filter(f -> Set.of("garden.visitor_log", "garden.visitor_value").contains(f.id().value())).toList();
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(), features));
        game.prices().name("HAY", "Enchanted Hay Bale").bazaar("HAY", 10, 6)
                .name("FLOUR", "Fine Flour").bazaar("FLOUR", 900, 300).npc("LARGE_WALNUT", 4500);
        game.kernel().settings().set(io.github.maltenn.skyblockultimate.api.price.BazaarTax.SETTING, 0L);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("garden");
        chat(PROFILE + "1");
        values = game.session().values();
        state = game.kernel().services().get(SkyblockState.class);
        game.services().triggers().listen(Id.of("garden.visitor_accepted"), events::add);
        game.services().triggers().listen(Id.of("garden.visitor_gone"), events::add);
    }

    @AfterEach void safe() {
        assertTrue(game.services().itemGuard().isEmpty());
        assertEquals(List.of(), game.alerts());
        assertEquals(List.of(), game.errors());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, island, null));
    }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }

    private void tab(String name) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of("          Coop (1)", "Me",
                "", "               Info", "Area: Garden", name.isEmpty() ? "Visitors: (0)" : "Visitors: (1)",
                " " + name, " Next Visitor: 5m").stream().map(GameText::of).toList()));
    }

    private void show(String title, String item, String... lore) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(12, "minecraft:clay", null, 1,
                GameText.of(item), Arrays.stream(lore).map(GameText::of).toList()))));
    }

    private void offer() {
        tab("Sam");
        show("Sam", "Accept Offer", "ITEMS REQUIRED", "Enchanted Hay Bale x2,240", "Rewards:",
                "+5 Bits", "+150 Brass ❤", "+2x Fine Flour", "Click to accept!");
    }

    private void waitForTab() {
        now = now.plusSeconds(4);
        game.ticks(12);
    }

    private long count(String key) { return values.get(VisitorLog.counter(key)).orElseThrow(); }

    /** The offer is judged after the Bazaar tax. What it brought is booked at its price, like every tracker. */
    @Test void anAcceptedOfferIsBookedAtItsPrice() {
        game.kernel().settings().set(io.github.maltenn.skyblockultimate.api.price.BazaarTax.SETTING, 125L);
        offer();
        assertEquals(-17307.5, values.get(VisitorValue.TOTAL).orElseThrow(), 1e-6);
        chat("  OFFER ACCEPTED with Sam (RARE)");
        tab("");
        waitForTab();
        assertEquals(-17300, count("profit_total"));
    }

    @Test void earnedAndSeenAreIndependent() {
        offer();
        assertEquals(-17300d, values.get(VisitorValue.TOTAL).orElseThrow());
        assertEquals(0, count("profit"));
        chat("  OFFER ACCEPTED with Sam (RARE)");
        tab("");
        waitForTab();
        assertEquals(1, count("accepted"));
        assertEquals(150, count("brass"));
        assertEquals(-17300, count("profit_total"));
        assertEquals(-17300d, values.get(VisitorValue.TOTAL).orElseThrow());
        assertEquals("Sam", values.get(VisitorLog.LAST).orElseThrow());
        assertEquals(List.of(Map.of("name", "Sam", "profit", -17300L, "brass", 150L,
                "rarity", "rare", "priced", true)), events);
        var card = values.get(VisitorLog.CARD).orElseThrow();
        assertEquals("Sam −17.3k", card.last());
        assertTrue(card.hud().toString().contains("Profit"));
    }

    @Test void inferRefusalAndLeft() {
        offer();
        tab("");
        waitForTab();
        tab("Duke");
        tab("");
        waitForTab();
        assertEquals(1, count("refused"));
        assertEquals(1, count("left_total"));
        assertEquals(List.of(Map.of("name", "Sam", "outcome", "refused"),
                Map.of("name", "Duke", "outcome", "left")), events);
    }

    @Test void leaveGarden() {
        offer();
        location("hub");
        waitForTab();
        location("garden");
        assertEquals(0, count("refused_total"));
        assertEquals(0, count("left_total"));
        assertTrue(events.isEmpty());
    }

    @Test void switchProfiles() {
        offer();
        chat("OFFER ACCEPTED with Sam (RARE)");
        tab("Duke");
        chat(PROFILE + "2");
        tab("");
        waitForTab();
        assertEquals(0, count("left"));
        assertEquals(0, count("accepted_total"));
        chat("OFFER ACCEPTED with Duke (UNKNOWN)");
        assertEquals(false, events.getLast().get("priced"));
        assertEquals(0L, events.getLast().get("profit"));
        assertEquals(1, count("unpriced"));
        chat(PROFILE + "1");
        assertEquals(1, count("accepted_total"));
        assertEquals(0, count("profit"));
        assertEquals(-17300, count("profit_total"));
        game.kernel().settings().set(VisitorLog.SCOPE, "total");
        assertEquals(-17300, values.get(VisitorLog.CARD).orElseThrow().profit());
        assertEquals("Sam", values.get(VisitorLog.LAST).orElseThrow());
    }

    private String panel(boolean hover) {
        var panels = game.services().menuPanels();
        var layout = new ElementLayout(new FixedWidthMeasurer());
        var canvas = new TextCanvas(100, 70);
        if (hover) {
            var menu = state.menu().orElseThrow();
            panels.hover(menu, menu.items().getFirst(), false, Themes.MODERN, layout);
            panels.hoverDrawList().replay(canvas);
        } else {
            panels.update(new MenuContents(state.menu(), List.of()), Themes.MODERN, layout);
            panels.drawList().replay(canvas);
        }
        return canvas.toString();
    }

    @Test void enablingCardsAfterReadingHiddenPagesUsesTheLatestPage() {
        var settings = game.kernel().settings();
        settings.set(VisitorLog.PANEL, false);
        settings.set(VisitorLog.HOVER, false);
        chat("OFFER ACCEPTED with Duke (UNCOMMON)");
        show("(1/2) Visitor's Logbook", "Sam", "Times Visited: 2", "Offers Accepted: 0");
        show("(2/2) Visitor's Logbook", "Duke", "Times Visited: 3", "Offers Accepted: 2");
        settings.set(VisitorLog.PANEL, true);
        settings.set(VisitorLog.HOVER, true);
        assertTrue(panel(false).contains("40%"));
        assertTrue(panel(true).contains("Last seen"));
        show("(1/2) Visitor's Logbook", "Sam", "Times Visited: 7", "Offers Accepted: 0");
        assertTrue(panel(false).contains("20%"));
        assertFalse(panel(true).contains("Last seen"));
    }

    private void vinyl(String name, String last) {
        tab(name);
        game.accept(new Facts.MenuOpened(1, GameText.of(name), 54));
        game.accept(new Facts.MenuContents(1, List.of(
                new SlotItem(29, "minecraft:clay", null, 1, GameText.of("Accept Offer"),
                        java.util.stream.Stream.of("ITEMS REQUIRED", "Enchanted Hay Bale x2", "Rewards:", "+5 Bits")
                                .map(GameText::of).toList()),
                new SlotItem(48, "minecraft:clay", null, 1, GameText.of(last), List.of()))));
    }

    @Test void charmedVisitorsAreRememberedAndTheOthersCanBeMarked() {
        var settings = game.kernel().settings();
        settings.set(VisitorLog.MARK_UNCHARMED, true);
        vinyl("Sam", "This Visitor has been Charmed! ❤");
        vinyl("Duke", "Play a Vinyl");
        show("Visitor's Logbook", "Sam", "Times Visited: 3", "Offers Accepted: 2");
        var slots = game.services().slotOverlays();
        var menu = state.menu().orElseThrow();
        assertTrue(slots.menuSlotDecoration(menu.items().getFirst(), menu).isEmpty());
        assertTrue(panel(false).contains("Charmed"));
        assertTrue(panel(false).contains("1 of 1"));
        show("Visitor's Logbook", "Duke", "Times Visited: 3", "Offers Accepted: 2");
        menu = state.menu().orElseThrow();
        assertTrue(slots.menuSlotDecoration(menu.items().getFirst(), menu).isPresent());
        assertFalse(panel(false).contains("Charmed"));
        settings.set(VisitorLog.MARK_UNCHARMED, false);
        assertTrue(slots.menuSlotDecoration(menu.items().getFirst(), menu).isEmpty());
        // The other profile has charmed nobody, and coming back brings Sam back.
        chat(PROFILE + "2");
        show("Visitor's Logbook", "Sam", "Times Visited: 3", "Offers Accepted: 2");
        assertFalse(panel(false).contains("Charmed"));
        chat(PROFILE + "1");
        show("Visitor's Logbook", "Sam", "Times Visited: 4", "Offers Accepted: 2");
        assertTrue(panel(false).contains("Charmed"));
        vinyl("Sam", "Play a Vinyl");
        show("Visitor's Logbook", "Sam", "Times Visited: 3", "Offers Accepted: 2");
        assertFalse(panel(false).contains("Charmed"));
    }

    @Test void bookAndSwitches() {
        chat("OFFER ACCEPTED with Duke (UNCOMMON)");
        var visited = ValueKey.of("garden.logbook_visited", Long.class);
        show("(1/2) Visitor's Logbook", "Sam", "Times Visited: 2", "Offers Accepted: 0");
        assertTrue(values.get(visited).isEmpty());
        assertTrue(panel(false).contains("1/2 pages"));
        assertFalse(panel(false).contains("%"));
        assertFalse(panel(true).contains("Last seen"));
        var menu = state.menu().orElseThrow();
        var slots = game.services().slotOverlays();
        assertTrue(slots.menuSlotDecoration(menu.items().getFirst(), menu).isPresent());
        var settings = game.kernel().settings();
        settings.set(VisitorLog.MARK, false);
        assertTrue(slots.menuSlotDecoration(menu.items().getFirst(), menu).isEmpty());
        game.accept(new Facts.MenuOpened(1, GameText.of("(2/2) Visitor's Logbook"), 54));
        assertTrue(values.get(visited).isEmpty());
        show("(2/2) Visitor's Logbook", "Duke", "Times Visited: 3", "Offers Accepted: 2");
        assertEquals(5, values.get(visited).orElseThrow());
        assertEquals(1, values.get(ValueKey.of("garden.logbook_never", Long.class)).orElseThrow());
        assertEquals(2, values.get(ValueKey.of("garden.logbook_accepted", Long.class)).orElseThrow());
        assertTrue(panel(false).contains("All pages"));
        assertTrue(panel(false).contains("40%"));
        assertTrue(panel(true).contains("Last seen"));
        settings.set(VisitorLog.HOVER, false);
        assertFalse(panel(true).contains("Last seen"));
        settings.set(VisitorLog.PANEL, false);
        assertFalse(panel(false).contains("All pages"));
        settings.set(VisitorLog.PANEL, true);
        assertTrue(panel(false).contains("All pages"));
        var enabled = Setting.toggle("garden.visitor_log.enabled", true);
        settings.set(enabled, false);
        game.kernel().features().refresh();
        assertTrue(values.get(visited).isEmpty());
        assertTrue(values.get(VisitorLog.CARD).isEmpty());
        assertFalse(panel(false).contains("All pages"));
        settings.set(enabled, true);
        game.kernel().features().refresh();
        assertEquals(1, count("accepted_total"));
    }
}
