package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class MayorBadgeTest {
    private static final String APPLE = "691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final String PEAR = "791d6a3b-23ea-4541-80b5-771facc73b16";
    private static final Instant NOW = Instant.parse("2026-12-25T14:00:00Z");
    private final List<Map<String, Object>> events = new ArrayList<>();
    private ReplayHarness game;
    private int window;

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> NOW, f -> f.id().value().equals("garden.mayor_badge"),
                new GeneratedModule().modules().getFirst());
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "garden", null));
        game.services().triggers().listen(MayorBadge.NEW, events::add);
    }

    @AfterEach void quiet() {
        assertEquals(List.of(), game.alerts());
        assertEquals(List.of(), game.errors());
    }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }
    private void accept(String name) { chat("  OFFER ACCEPTED with " + name + " (LEGENDARY)"); }
    private long count() { return game.session().values().get(MayorBadge.SERVED).orElseThrow(); }
    private String left() { return game.session().values().get(MayorBadge.MISSING).orElseThrow(); }

    private static SlotItem item(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:player_head", null, 1, GameText.of(name),
                Arrays.stream(lore).map(GameText::of).toList());
    }

    private static SlotItem entry(int slot, String name, String accepted) {
        return item(slot, name, "Times Visited: 22", "Offers Accepted: " + accepted);
    }

    private Menu open(String title, SlotItem... items) {
        game.accept(new Facts.MenuOpened(++window, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(window, List.of(items)));
        return game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    private String panel() {
        var panels = game.services().menuPanels();
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        panels.update(new MenuContents(menu, List.of()), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(100, 70);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    private String offer(String name, String accepted) {
        open(name, entry(13, name, accepted), item(29, "Accept Offer", "Items Required:", "Fine Flour x3",
                "Rewards:", "+5 Bits", "Click to give!"), item(33, "Refuse Offer", "Click to refuse!"));
        return panel();
    }

    private List<String> calendar(String name) {
        var menu = open("Calendar and Events", item(38, name, "Perks"));
        return game.services().tooltips().menuLines(menu, menu.items().getFirst()).stream()
                .map(line -> line.line().text()).toList();
    }

    private void office() {
        game.election(Optional.of(new Election.Snapshot("Cole", "key", List.of(),
                Optional.of(new Election.Minister("Paul", new Election.Perk("EZPZ", ""))),
                Election.Term.at(NOW).year(), NOW, List.of(), false)));
    }

    @Test void partialLogbookThenAllEight() {
        chat("Profile ID: " + APPLE);
        open("(1/2) Visitor's Logbook", entry(12, "Mayor Cole", "0"), entry(13, "Mayor Marina", "21"));
        assertTrue(panel().contains("Mayors 1/8 · Next at 3"));
        assertTrue(panel().contains("Not seen"));
        assertEquals("Cole", left());
        open("(2/2) Visitor's Logbook", entry(12, "Aatrox", "1"), entry(13, "Mayor Foxy", "3"),
                entry(14, "Jerry", "1"), entry(15, "Mayor Diana", "1"));
        assertEquals(4, count());
        assertTrue(panel().contains("Next at 5"));
        assertTrue(panel().contains("Cole"));
        assertEquals(List.of(), events);
        accept("Mayor Cole");
        assertTrue(panel().contains("Next at 8"));
        accept("Diaz");
        accept("Mayor Finnegan");
        accept("Paul");
        open("Visitor's Logbook", entry(13, "Cole", "0"));
        assertEquals(8, count());
        assertEquals("", left());
        assertTrue(panel().contains("Mayors 8/8"));
        assertFalse(panel().contains("Next"));
        assertFalse(panel().contains("Not seen"));
        office();
        assertEquals(List.of(), calendar("Mayor Cole"));
    }

    @Test void refusedOfferAndRoseOnlyForConfirmedIncumbent() {
        chat("Profile ID: " + APPLE);
        office();
        assertTrue(calendar("Mayor Cole").isEmpty());
        assertTrue(offer("Mayor Marina", "1,021").contains("Already served"));
        open("Mayor Paul", entry(13, "Mayor Paul", "0"), item(29, "Accept Offer"));
        assertTrue(offer("Mayor Cole", "0").contains("New for the badge · 1/8"));
        game.accept(new Facts.MenuClosed(window));
        assertEquals(1, count());
        assertEquals(List.of(), events);
        assertEquals("Cole, Paul", left());
        game.warp("mini2", "hub", "Apple", APPLE);
        office();
        assertEquals(List.of("", "Cole: not served in the Garden yet", "Invite with a Bachelor's Rose"), calendar("Mayor Cole"));
        assertTrue(calendar("Minister Paul").isEmpty());
        assertTrue(calendar("Mayor Paul").isEmpty());
        accept("Mayor Cole");
        assertEquals(1, count());
    }

    @Test void earlyEvidenceWarpsAndProfileSwitches() {
        offer("Foxy", "0");
        accept("Mayor dIaNa");
        assertEquals(1, count());
        chat("Profile ID: " + APPLE);
        assertEquals(List.of(Map.of("name", "Diana", "count", 1L)), events);
        game.warp("mini2", "garden", "Apple", APPLE);
        accept("Diana");
        assertEquals(1, events.size());
        assertEquals("Foxy", left());
        game.warp("mini3", "garden", "Pear", PEAR);
        assertEquals(0, count());
        assertEquals("", left());
        accept("Cole");
        game.warp("mini4", "garden", "Apple", APPLE);
        assertEquals(1, count());
        assertTrue(offer("Mayor Diana", "0").contains("Already served"));
        assertEquals("Foxy", left());
        assertEquals(2, events.size());
    }

    @Test void earlyChatWaitsForSavedHistoryAndDoesNotRepeatAfterWarp() {
        chat("Profile ID: " + APPLE);
        offer("Cole", "21");
        assertTrue(events.isEmpty());
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "garden", null));
        accept("Mayor Cole");
        accept("Mayor Marina");
        accept("Paul");
        assertTrue(events.isEmpty());
        chat("Profile ID: " + APPLE);
        assertEquals(List.of(Map.of("name", "Marina", "count", 2L), Map.of("name", "Paul", "count", 3L)), events);
        assertEquals(3, count());
    }

    @Test void ignoresOtherVisitorsAndBrokenLabels() {
        chat("Profile ID: " + APPLE);
        game.kernel().services().get(Trackers.class).tracker(Id.of("garden.mayor_badge")).setLabel("Cole", "broken");
        game.warp("mini2", "garden", "Apple", APPLE);
        for (String name : List.of("Jerry", "St. Jerry", "Mayor Jerry", "Mayor Derpy", "Paul Jr.", "Mayor Cole Smith")) {
            accept(name);
            assertFalse(offer(name, "1").contains("Next"));
        }
        chat("OFFER ACCEPTED with Paul (RARE)");
        assertEquals(0, count());
        assertEquals("", left());
        assertTrue(offer("Cole", "unread").contains("Not seen"));
        assertTrue(offer("Mayor Cole", "0").contains("Next at 1"));
        accept("Cole");
        assertEquals(1, events.size());
    }
}
