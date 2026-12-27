package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.Stonks.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.StonksPatterns;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.command.HelpRegistry;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class StonksTest {
    private static final Id ID = Id.of("items.stonks");
    private static final String APPLE = "00000000-0000-0000-0000-000000000001";
    private static final String TITLE = "Stonks Auction";
    private ReplayHarness game;
    private Instant now = Instant.parse("2026-12-21T18:55:00Z");
    private Values values;
    private final List<String> lines = new ArrayList<>();
    private final List<Map<String, Object>> ending = new ArrayList<>(), over = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().iterator().next();
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> f.id().equals(ID)).toList()));
        values = game.session().values();
        values.observe(ValueKey.of("sbu.alert.line", String.class), l -> l.ifPresent(lines::add));
        game.services().triggers().listen(Id.of("items.stonks_ending"), ending::add);
        game.services().triggers().listen(Id.of("items.stonks_over"), over::add);
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
    }

    @AfterEach
    void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }
    private void profile() {
        chat("You are playing on profile: Apple");
        chat("Profile ID: " + APPLE);
    }
    private void warp(String island) { game.warp("mini2", island, "Apple", APPLE); }
    private void advance(long seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }
    private <T> T get(ValueKey<T> key) { return values.get(key).orElseThrow(); }
    private void paper(String duration, boolean bid) {
        game.accept(new Facts.MenuOpened(1, GameText.of(TITLE), 54));
        var lore = List.of("▶ TOP 100 - Stock of Stonks x25", "   Minimum Bid: 25,000,000 Coins",
                "▶ EVERYONE ELSE - Stock of Stonks x1", "Auction ends in " + duration,
                bid ? "Your current bid: 2,500,500 Coins" : "Your current bid: None",
                bid ? "Your current position: #2,004" : "Your current position: None");
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(13, "minecraft:paper", null, 1,
                GameText.of(TITLE), lore.stream().map(GameText::of).toList()))));
    }
    private String panel() {
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        panels.update(new MenuContents(game.kernel().services().get(SkyblockState.class).menu(), List.of()),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(120, 60);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }
    private void absent() {
        for (var key : List.of(SECONDS, BID, POSITION, BEST_PROFIT, CARD)) assertTrue(values.get(key).isEmpty(), key.toString());
    }

    @Test
    void quietUntilParticipation() {
        profile();
        advance(180);
        absent();
        game.election(StonksRoundTest.election(true, false));
        advance(37200);
        absent();
        assertTrue(lines.isEmpty() && ending.isEmpty() && over.isEmpty());
    }

    @Test
    void aNewRoundIsAnnouncedOnceToWhoAskedForIt() {
        var started = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("items.stonks_started"), started::add);
        profile();
        game.election(StonksRoundTest.election(true, false));
        game.kernel().settings().set(NEW_ROUND, true);
        advance(20);
        assertTrue(get(CARD).estimate());
        assertEquals(Element.EMPTY, get(CARD).draw(false));
        long left = get(CARD).seconds();
        assertTrue(left > 0 && left <= 37200, "" + left);
        advance(left - 1);
        assertTrue(lines.isEmpty());
        warp("dynamic");
        advance(2);
        assertEquals(List.of("New Stonks round"), lines);
        assertEquals(1, started.size());
        warp("hub");
        advance(20);
        assertEquals(1, lines.size());
        // Two rounds later: nothing to announce, that one is long under way.
        now = now.plusSeconds(2 * 37200);
        warp("hub");
        advance(20);
        assertEquals(1, lines.size());
    }

    @Test
    void panelRepricesAndCloses() {
        profile();
        paper("1h 10m", true);
        assertTrue(panel().contains("1M each"));
        assertTrue(values.get(BEST_PROFIT).isEmpty());
        game.prices().bazaar("STOCK_OF_STONKS", 3000000, 1500000);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        String text = panel();
        for (String part : List.of("Top 100", "×25", "+12.5M", "Everyone else", "2M each", "−500k")) {
            assertTrue(text.contains(part), text);
        }
        assertEquals(12500000L, get(BEST_PROFIT));
        assertEquals(2004L, get(POSITION));
        assertFalse(get(CARD).happening());
        assertTrue(get(CARD).draw(true).toString().contains("#2004"));
        game.prices().valuation(Valuation.NPC);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.VALUATION));
        assertFalse(panel().contains("+12.5M"));
        assertTrue(panel().contains("2M each"));
        assertTrue(values.get(BEST_PROFIT).isEmpty());
        game.accept(new Facts.MenuClosed(1));
        game.accept(new Facts.MenuOpened(2, GameText.of("Other"), 54));
        assertFalse(panel().contains("Stonks"));
    }

    @Test
    void reminderUsesEarlyEdgeOnceEvenAcrossWarps() {
        profile();
        game.kernel().settings().set(SOUND, true);
        paper("11m", false);
        game.accept(new Facts.MenuClosed(1));
        advance(60);
        assertTrue(get(CARD).happening());
        assertTrue(lines.isEmpty());
        advance(300);
        assertEquals(List.of(Map.of("seconds", 300L)), ending);
        assertEquals(1, lines.size());
        assertTrue(game.alerts().contains("sound PING"));
        warp("dynamic");
        advance(20);
        warp("combat_3");
        advance(360);
        assertEquals(1, lines.size());
        assertEquals(1, ending.size());
        assertTrue(over.isEmpty());
        absent();
    }

    @Test
    void theReminderOffersTheWarpUntilYouAreThere() {
        var help = game.services().helpOffers();
        help.setKey("H");
        var sent = new ArrayList<String>();
        profile();
        paper("11m", false);
        game.accept(new Facts.MenuClosed(1));
        advance(60);
        assertTrue(help.next().isEmpty());
        advance(300);
        assertEquals("Warp to Stonks", help.next().orElseThrow().button());
        warp("garden");
        advance(1);
        assertTrue(help.next().isPresent(), "Still offered elsewhere, without another line");
        assertEquals(1, lines.size());
        advance(1);
        assertEquals(HelpRegistry.Result.SENT, help.press(sent::add));
        assertEquals(HelpRegistry.Result.NOTHING, help.press(sent::add));
        assertEquals(List.of("warp stonks"), sent);
        warp("hub");
        advance(1);
        assertTrue(help.next().isEmpty(), "You are there");
        paper("4m", true);
        warp("garden");
        advance(1);
        assertTrue(help.next().isEmpty(), "You have a bid");
    }

    @Test
    void theEndOfARoundInARunIsToldAfterIt() {
        profile();
        paper("3m", true);
        game.accept(new Facts.MenuClosed(1));
        warp("dungeon");
        advance(240);
        assertEquals(1, over.size());
        assertEquals(List.of(), lines);
        warp("hub");
        game.ticks(100);
        assertEquals(1, game.said().stream().filter(s -> s.contains("While you fought · Stonks Auction over, claim at Richard")
                || s.contains("While you fought: Stonks Auction over, claim at Richard")).count(), game.said().toString());
    }

    @Test
    void aMissedRoundIsNotTold() {
        profile();
        paper("8m", false);
        game.accept(new Facts.MenuClosed(1));
        warp("dungeon");
        advance(240);
        assertEquals(1, ending.size());
        advance(900);
        warp("hub");
        game.ticks(100);
        assertEquals(0, game.said().stream().filter(s -> s.contains("ends soon")).count(), game.said().toString());
    }

    @Test
    void neverOutOfARunOrTheRift() {
        var help = game.services().helpOffers();
        profile();
        paper("6m", false);
        game.accept(new Facts.MenuClosed(1));
        advance(60);
        assertTrue(help.next().isPresent());
        for (String busy : List.of("dungeon", "kuudra", "rift")) {
            warp(busy);
            advance(1);
            assertTrue(help.next().isEmpty(), busy);
            warp("garden");
            advance(1);
            assertTrue(help.next().isPresent(), "after " + busy);
        }
    }

    @Test
    void noWarpAfterTheMenuOrTheEndOrWithoutTheReminder() {
        var help = game.services().helpOffers();
        profile();
        paper("6m", false);
        game.accept(new Facts.MenuClosed(1));
        advance(60);
        assertTrue(help.next().isPresent());
        paper("5m", false);
        assertTrue(help.next().isEmpty(), "The menu is open");
        warp("garden");
        advance(1);
        assertTrue(help.next().isPresent());
        game.kernel().settings().set(REMIND_MINUTES, 0L);
        advance(1);
        assertTrue(help.next().isEmpty());
        game.kernel().settings().set(REMIND_MINUTES, 5L);
        advance(1);
        assertTrue(help.next().isPresent());
        advance(400);
        assertTrue(help.next().isEmpty());
    }

    @Test
    void menuBeforeIdentityWaitsForSavedReminderFlag() {
        profile();
        paper("4m", false);
        assertEquals(1, ending.size());
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        paper("4m", false);
        profile();
        advance(10);
        assertEquals(1, ending.size());
        assertEquals(1, lines.size());
    }

    @Test
    void pendingBidSurvivesWarpsAndResultUsesLateEdge() {
        paper("20m", false);
        chat(StonksPatterns.PLACED.examples().getFirst());
        chat(StonksPatterns.RAISED.examples().getFirst());
        profile();
        assertEquals(2200002L, get(BID));
        warp("dynamic");
        assertTrue(get(CARD).happening());
        assertEquals(1200L, get(SECONDS));
        advance(61);
        assertFalse(get(CARD).happening());
        warp("combat_3");
        assertEquals(2200002L, get(BID));
        assertEquals(1139L, get(SECONDS));
        advance(900);
        advance(239);
        assertTrue(lines.isEmpty() && ending.isEmpty());
        now = now.plusSeconds(60);
        warp("hub");
        assertEquals(List.of(Map.of("bid", 2200002L)), over);
        assertEquals(List.of("Stonks Auction over · claim at Richard"), lines);
        warp("dynamic");
        advance(10);
        assertEquals(1, over.size());
        assertEquals(1, lines.size());
        absent();
        game.election(StonksRoundTest.election(false, true));
        var estimate = get(CARD);
        assertFalse(estimate.happening());
        assertEquals(Element.EMPTY, estimate.draw(false));
        assertTrue(estimate.draw(true).toString().contains("~"));
        assertTrue(values.get(SECONDS).isEmpty());
        advance(37200);
        assertTrue(get(CARD).estimate(), "a later round nobody opened still has an estimated end");
        assertEquals(Element.EMPTY, get(CARD).draw(false));
        assertTrue(values.get(SECONDS).isEmpty());
        assertEquals(1, lines.size());
    }

    @Test
    void profileSwitchAndLateReturn() {
        profile();
        paper("15m", true);
        chat("You are playing on profile: Banana");
        chat("Profile ID: 00000000-0000-0000-0000-000000000002");
        absent();
        assertFalse(panel().contains("Stonks"));
        profile();
        assertEquals(2500500L, get(BID));
        assertEquals(2004L, get(POSITION));
        now = now.plusSeconds(1561);
        warp("dynamic");
        assertTrue(lines.isEmpty() && over.isEmpty());
        absent();
    }

    @Test
    void mutedLinesStillFireAndMenuCorrectsChat() {
        profile();
        game.kernel().settings().set(REMIND_MINUTES, 0L);
        game.kernel().settings().set(RESULT_LINE, false);
        paper("3m", false);
        assertEquals(1, ending.size());
        chat(StonksPatterns.PLACED.examples().getFirst());
        paper("3m", true);
        advance(240);
        assertEquals(List.of(Map.of("bid", 2500500L)), over);
        assertTrue(lines.isEmpty());
    }

    @Test
    void disableWithdrawsEverythingAndEnableReadsOpenMenu() {
        profile();
        game.prices().bazaar("STOCK_OF_STONKS", 3000000, 1500000);
        paper("15m", true);
        assertTrue(panel().contains("Stonks"));
        var enabled = Setting.toggle("items.stonks.enabled", true);
        game.kernel().settings().set(enabled, false);
        game.kernel().features().refresh();
        absent();
        assertFalse(panel().contains("Stonks"));
        game.kernel().settings().set(enabled, true);
        game.kernel().features().refresh();
        assertEquals(12500000L, get(BEST_PROFIT));
        assertTrue(panel().contains("Stonks"));
    }
}
