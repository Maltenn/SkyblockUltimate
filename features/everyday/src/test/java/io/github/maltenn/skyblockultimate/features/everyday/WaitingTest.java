package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WaitingTest {
    private static final String APPLE = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
    private static final String PEAR = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb";

    @TempDir Path folder;
    private Instant now = Instant.parse("2026-12-14T16:20:00Z");
    private final Map<String, ValuePublisher<?>> others = new HashMap<>();
    private ReplayHarness game;
    private Settings settings;
    private int server;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        settings.set(EventTimers.REMIND, false);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        join(APPLE);
    }

    @AfterEach
    void noErrors() {
        assertEquals(List.of(), game.errors());
    }

    private void join(String profile) {
        warp("hub", profile);
    }

    private void warp(String mode, String profile) {
        game.warp("mini" + ++server, mode, profile.equals(APPLE) ? "Apple" : "Pear", profile);
    }

    /** What another module publishes. */
    @SuppressWarnings("unchecked")
    private <T> void other(String key, T value) {
        ((ValuePublisher<T>) others.computeIfAbsent(key, k -> game.session().values()
                .publish(ValueKey.of(k, (Class<T>) value.getClass())))).set(value);
    }

    private void seconds(int count) {
        for (int i = 0; i < count; i++) {
            now = now.plusSeconds(1);
            game.ticks(20);
        }
    }

    private void frame() {
        game.hud().frame(new TextCanvas(400, 300), new HudSpace(1200, 900, 1, 1), Map.of(), null);
    }

    private void away(int minutes) {
        now = now.plusSeconds(minutes * 60L);
    }

    private boolean shown() {
        return game.session().values().get(Id.of("everyday.waiting_shown")).map(Boolean.TRUE::equals).orElse(false);
    }

    private String card() {
        return game.session().values().get(ValueKey.of("everyday.waiting_card", Waiting.Card.class))
                .map(card -> text(card.draw())).orElse("");
    }

    /** Rows with a bar between them. */
    private static String text(Element element) {
        return switch (element) {
            case Element.Text text -> text.spans().stream().map(span -> span.text()).collect(Collectors.joining()).strip();
            case Element.Box box -> text(box.child());
            case Element.Flex flex -> text(flex.child());
            case Element.Flow flow -> flow.children().stream().map(WaitingTest::text).filter(part -> !part.isEmpty())
                    .collect(Collectors.joining(flow.horizontal() ? " " : " | "));
            default -> "";
        };
    }

    private String today() {
        return game.services().modCommands().run("today").text();
    }

    @Test
    void aNewPlayerSeesNothing() {
        other("mining.forge_ready", 2L);
        seconds(120);
        assertEquals(false, shown(), "no earlier session is known");
    }

    @Test
    void itComesAfterARealAbsenceAndGoesByItself() {
        other("mining.forge_ready", 2L);
        other("mining.forge_free", 3L);
        seconds(5);
        away(20);
        join(APPLE);
        seconds(20);
        assertEquals(false, shown(), "twenty minutes are a crash or a look elsewhere");
        away(45);
        join(APPLE);
        seconds(3);
        assertEquals(false, shown(), "the others are still reading");
        seconds(4);
        assertTrue(card().contains("Forge 2 items ready"), card());
        assertTrue(card().contains("Forge 3 free slots"), card());
        warp("garden", APPLE);
        seconds(3);
        assertTrue(shown(), "a warp in its minute goes on with it");
        warp("hub", APPLE);
        other("mining.forge_ready", 0L);
        other("mining.forge_free", 0L);
        seconds(8);
        assertEquals(false, shown(), "all done");
        other("mining.forge_ready", 1L);
        seconds(10);
        assertEquals(false, shown(), "it comes once");
    }

    @Test
    void nothingWaitsMeansNoCard() {
        seconds(5);
        away(600);
        join(APPLE);
        seconds(40);
        assertEquals(false, shown());
        other("mining.forge_ready", 1L);
        seconds(5);
        assertEquals(false, shown(), "that is news of its own by now");
    }

    @Test
    void dailiesOnlyWhenDoneBeforeAndOpenAgain() {
        other("mining.fetchur_done", false);
        seconds(5);
        away(60);
        join(APPLE);
        seconds(35);
        assertEquals(false, shown(), "this player never helped Fetchur");
        other("mining.fetchur_done", true);
        seconds(1);
        game.services().triggers().fire(Id.of("items.experiment_claimed"), Map.of("task", "superpairs"));
        game.services().triggers().fire(Id.of("items.experiment_claimed"), Map.of("task", "chronomatron"));
        away(23 * 60);
        other("mining.fetchur_done", false);
        join(APPLE);
        seconds(7);
        assertEquals("Waiting for you | Open today Fetchur", card(), "the experiments not before a day has passed");
        away(120);
        join(APPLE);
        seconds(7);
        assertEquals("Waiting for you | Open today Fetchur, Experiments", card());
        away(15 * 24 * 60);
        join(APPLE);
        seconds(35);
        assertEquals(false, shown(), "given up");
    }

    @Test
    void whatWasGivenUpIsNotIdle() {
        other("garden.composter_left", 0L);
        other("mining.forge_free", 5L);
        seconds(5);
        away(60);
        join(APPLE);
        seconds(35);
        assertEquals(false, shown(), "neither ever ran");
        other("garden.composter_left", 600L);
        seconds(2);
        away(60);
        other("garden.composter_left", 0L);
        join(APPLE);
        seconds(7);
        assertTrue(card().contains("Composter Empty"), card());
        assertFalse(card().contains("/warp"), "no command without a key: " + card());
    }

    @Test
    void everyProfileHasItsOwnAbsence() {
        other("mining.forge_ready", 1L);
        seconds(5);
        away(60);
        join(APPLE);
        seconds(7);
        assertTrue(shown());
        join(PEAR);
        seconds(7);
        assertEquals(false, shown(), "first time on this profile");
        away(60);
        join(PEAR);
        seconds(7);
        assertTrue(shown());
    }

    @Test
    void itWaitsForARunAndForTheOwnersIsland() {
        other("mining.forge_ready", 1L);
        seconds(5);
        away(60);
        warp("dungeon", APPLE);
        seconds(120);
        assertEquals(false, shown());
        warp("hub", APPLE);
        seconds(7);
        assertTrue(shown());
    }

    @Test
    void aFightStopsItsMinute() {
        other("mining.forge_ready", 1L);
        seconds(5);
        away(60);
        join(APPLE);
        seconds(6);
        frame();
        seconds(10);
        assertTrue(shown());
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Slay the boss!"))));
        seconds(90);
        assertEquals(false, shown(), "not in a fight");
        other("items.kat_waiting", "Tiger");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Purse: 1"))));
        seconds(3);
        assertTrue(card().contains("Kat Tiger done"), card());
        frame();
        seconds(70);
        assertEquals(false, shown(), "its minute is over");
    }

    @Test
    void theCardOfOneProfileDoesNotSilenceTheOther() {
        game.accept(new Facts.Chat(GameText.of("[Auction] Sky bought Book for 5,000 coins CLICK"), false));
        seconds(2);
        join(PEAR);
        manage("Buy it now: 870,000,000 coins", "Ends in: 31m 10s"); // while Apple's card stands
        seconds(2);
        away(15);
        join(PEAR);
        seconds(2);
        away(16);
        join(APPLE);
        seconds(8);
        assertTrue(card().contains("Auctions 1 to collect"), card());
        join(PEAR);
        seconds(8);
        assertEquals(false, shown(), "a quarter of an hour is no absence");
        assertTrue(game.alerts().contains("title Hyperion: auction over, collect at the Auction House"),
                () -> game.alerts().toString());
    }

    @Test
    void aLongVisitDoesNotSwallowNewsAndTheNextLoginHasTheCard() {
        manage("Buy it now: 870,000,000 coins", "Ends in: 1h 40m");
        seconds(5);
        away(60);
        warp("dynamic", APPLE);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK GUEST"), List.of()));
        seconds(310);
        assertEquals(false, shown(), "the menus here are the owner's");
        for (int i = 0; i < 40; i++) {
            away(1);
            seconds(1);
        }
        assertTrue(game.alerts().contains("title Hyperion: auction over, collect at the Auction House"),
                () -> game.alerts().toString());
        away(2);
        join(APPLE);
        seconds(8);
        assertTrue(card().contains("Auctions 1 to collect"), card());
    }

    @Test
    void aVisitAfterTheCardWasSeenDoesNotSwallowNews() {
        visitWithTheCard(true);
        assertEquals(false, shown());
    }

    @Test
    void aVisitBeforeTheCardWasSeenDoesNotSwallowNewsAndTheCardStillComes() {
        visitWithTheCard(false);
        join(APPLE);
        seconds(8);
        assertTrue(card().contains("Auctions 2 to collect"), card());
    }

    /** The card stands, then the player visits a friend for three hours. A listing ends 100 minutes into it. */
    private void visitWithTheCard(boolean drawn) {
        manage("Buy it now: 870,000,000 coins", "Ends in: 2h 40m");
        game.accept(new Facts.Chat(GameText.of("[Auction] Sky bought Book for 5,000 coins CLICK"), false));
        seconds(5);
        away(60);
        join(APPLE);
        seconds(8);
        assertTrue(card().contains("Auctions 1 to collect"), card());
        if (drawn) {
            frame();
            seconds(2);
        }
        warp("dynamic", APPLE);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK GUEST"), List.of()));
        seconds(310);
        assertEquals(false, shown(), "the menus here are the owner's");
        for (int i = 0; i < 175; i++) {
            away(1);
            seconds(1);
        }
        assertTrue(game.alerts().contains("title Hyperion: auction over, collect at the Auction House"),
                () -> game.alerts().toString());
    }

    @Test
    void whatGetsReadyInTheFirstMinuteOfAVisitIsToldAfterIt() {
        startVisit();
        seconds(150);
        assertTrue(game.alerts().contains("title Hyperion: auction over, collect at the Auction House"),
                () -> game.alerts().toString());
    }

    private void startVisit() {
        settings.set(Waiting.SECONDS, 60L); // long enough to still stand after the visits
        manage("Buy it now: 870,000,000 coins", "Ends in: 1h 0m 30s");
        game.accept(new Facts.Chat(GameText.of("[Auction] Sky bought Book for 5,000 coins CLICK"), false));
        seconds(5);
        away(60);
        join(APPLE);
        seconds(8);
        frame();
        seconds(2);
        guest();
    }

    private void guest() {
        warp("dynamic", APPLE);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK GUEST"), List.of()));
    }

    private long auctionNotices() {
        return game.alerts().stream().filter(a -> a.contains("auction over") || a.contains("Auctions · ")).count();
    }

    private void secondVisit() {
        startVisit();
        seconds(30);
        assertEquals(0, auctionNotices());
        guest();
    }

    @Test
    void aSecondVisitDoesNotLoseTheAuctionNotice() {
        secondVisit();
        seconds(150);
        assertEquals(1, auctionNotices(), () -> game.alerts().toString());
        join(APPLE);
        seconds(8);
        assertEquals(false, shown());
        assertEquals(1, auctionNotices());
    }

    @Test
    void aThirdVisitStillTellsItOnce() {
        secondVisit();
        seconds(5);
        guest();
        seconds(150);
        join(APPLE);
        seconds(8);
        assertEquals(false, shown());
        assertEquals(1, auctionNotices());
    }

    @Test
    void homeInTimeForTheCard() {
        startVisit();
        seconds(30);
        join(APPLE);
        seconds(5);
        assertTrue(card().contains("Auctions 2 to collect"), card());
        frame();
        seconds(70);
        join(APPLE);
        seconds(8);
        assertEquals(false, shown());
        assertEquals(0, auctionNotices());
    }

    @Test
    void collectedBeforeTheMinuteEnds() {
        secondVisit();
        game.accept(new Facts.Chat(GameText.of("You collected 861,300,000 coins from selling Hyperion to Sky in an auction!"), false));
        game.accept(new Facts.Chat(GameText.of("You collected 5,000 coins from selling Book to Sky in an auction!"), false));
        assertEquals(0L, game.session().values().get(Id.of("auctions.to_collect")).orElseThrow());
        seconds(150);
        join(APPLE);
        seconds(8);
        assertEquals(false, shown());
        assertEquals(0, auctionNotices());
    }

    @Test
    void aDifferentProfileDoesNotInheritTheNotice() {
        secondVisit();
        join(PEAR);
        seconds(150);
        assertEquals(false, shown());
        assertEquals(0, auctionNotices());
        manage("Buy it now: 870,000,000 coins", "Ends in: 10m 0s");
        away(11);
        join(PEAR);
        seconds(8);
        assertEquals(1, auctionNotices(), "Pear still hears its own news");
    }

    @Test
    void disablingAfterTheWarpReleasesTheNews() {
        secondVisit();
        seconds(5);
        settings.set(Setting.toggle("everyday.waiting.enabled", true), false);
        seconds(90);
        assertEquals(1, auctionNotices());
        assertEquals(false, shown());
    }

    @Test
    void hidingAfterTheWarpReleasesTheNews() {
        secondVisit();
        seconds(5);
        var layout = game.hud();
        layout.layout().put(null, Id.of("everyday.waiting"), layout.defaultLayout(Id.of("everyday.waiting")).withHidden(true));
        frame();
        seconds(90);
        assertEquals(1, auctionNotices());
        assertEquals(false, shown());
    }

    @Test
    void visitsWithoutNewsDoNotBringAnotherCard() {
        settings.set(Waiting.SECONDS, 60L);
        other("mining.forge_ready", 1L);
        away(60);
        join(APPLE);
        seconds(8);
        frame();
        seconds(2);
        guest();
        seconds(30);
        guest();
        seconds(150);
        join(APPLE);
        seconds(8);
        assertEquals(false, shown());
        assertEquals(List.of(), game.alerts());
    }

    @Test
    void anAbsenceIsKeptWhenThePlayerLeavesBeforeTheCard() {
        chat("[Auction] Sky bought Book for 5,000 coins CLICK");
        game.accept(new Facts.Chat(GameText.of("[Auction] Sky bought Bow for 5,000 coins CLICK"), false));
        seconds(5);
        away(60);
        warp("dungeon", APPLE);
        seconds(60);
        game.services().flush();
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        away(2);
        join(APPLE);
        seconds(8);
        assertTrue(card().contains("Auctions 1 to collect"), card());
        frame();
        seconds(3);
        join(APPLE);
        seconds(70);
        assertEquals(false, shown(), "once is enough");
    }

    @Test
    void notOnAlpha() {
        other("mining.forge_ready", 1L);
        seconds(5);
        away(60);
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("BETA"));
        game.accept(new Facts.Location("mini9", "SKYBLOCK", null, "hub", null));
        for (String line : List.of("You are playing on profile: Apple", "Profile ID: " + APPLE)) {
            game.accept(new Facts.Chat(GameText.of(line), false));
        }
        seconds(10);
        assertEquals(false, shown());
    }

    @Test
    void itTellsWhatTheNoticesWouldAndNothingTwice() {
        chat("[Auction] Sky bought Book for 5,000 coins CLICK");
        manage("Buy it now: 870,000,000 coins", "Ends in: 10m 0s");
        seconds(2);
        away(60);
        int before = game.alerts().size();
        join(APPLE);
        seconds(8);
        assertEquals(before, game.alerts().size(), () -> game.alerts().toString());
        assertTrue(card().contains("Auctions 1 to collect"), card());
    }

    @Test
    void withTheCardOffTheNoticesAreAsBefore() {
        settings.set(Setting.toggle("everyday.waiting.enabled", true), false);
        manage("Buy it now: 870,000,000 coins", "Ends in: 10m 0s");
        seconds(2);
        away(60);
        join(APPLE);
        seconds(3);
        assertTrue(game.alerts().contains("title Hyperion: auction over, collect at the Auction House"),
                () -> game.alerts().toString());
    }

    @Test
    void aCardTheHudDoesNotShowSilencesNobody() {
        var layout = game.hud();
        layout.layout().put(null, Id.of("everyday.waiting"), layout.defaultLayout(Id.of("everyday.waiting")).withHidden(true));
        frame();
        manage("Buy it now: 870,000,000 coins", "Ends in: 10m 0s");
        seconds(2);
        away(60);
        join(APPLE);
        seconds(3);
        assertTrue(game.alerts().contains("title Hyperion: auction over, collect at the Auction House"),
                () -> game.alerts().toString());
    }

    @Test
    void onDemandItAlsoSaysWhatRuns() {
        assertEquals("Nothing is waiting for you", today());
        other("mining.forge_free", 2L);
        other("mining.forge_best", "Golden Plate");
        other("mining.forge_next", 7_500L);
        other("items.minions_next_full_seconds", 10_800L);
        assertEquals("", today());
        assertEquals("Waiting for you | Forge 2 free slots | Before you leave | Best Forge job Golden Plate"
                + " | Forge next in 2h 5m | Minions next full in ~3h", card());
        assertEquals("", today(), "again hides it");
        assertEquals(false, shown());
    }

    @Test
    void auctionsACoopMemberMayHaveCollected() {
        game.warp("coop1", "hub", "Apple (Co-op)", APPLE);
        game.accept(new Facts.Chat(GameText.of("[Auction] Sky bought Book for 812,000,000 coins CLICK"), false));
        seconds(5);
        away(2 * 24 * 60);
        game.warp("coop2", "hub", "Apple (Co-op)", APPLE);
        seconds(7);
        assertTrue(card().contains("Auctions 1 seen 2d ago · 812M"), card());
    }

    @Test
    void mobTypesToClaimAreARow() {
        other("combat.mob_types_waiting", 2L);
        seconds(5);
        away(60);
        join(APPLE);
        seconds(7);
        assertTrue(card().contains("Mob types 2 to claim"), card());
    }

    @Test
    void threeLinesAndAllOfThemOnDemand() {
        for (String key : List.of("items.bazaar_orders_claimable", "mining.forge_ready", "dungeon.croesus_unclaimed",
                "items.shop_upgrades_ready", "garden.contest_unclaimed", "combat.boss_rewards_waiting",
                "mining.forge_free", "items.minions_known", "items.minions_full")) other(key, 2L);
        other("items.kat_waiting", "Tiger");
        other("items.kat_free", true);
        seconds(5);
        away(60);
        join(APPLE);
        seconds(7);
        // Ten: seven ready, three idle.
        assertTrue(card().contains("Bazaar") && card().contains("Forge 2 items ready") && card().contains("Croesus"), card());
        assertFalse(card().contains("Kat"), card());
        assertTrue(card().contains("+7 more · /sbu today"), card());
        assertEquals("", today());
        assertTrue(card().contains("Kat Tiger done") && card().contains("Minions"), card());
        assertFalse(card().contains("more"), card());
    }

    @Test
    void itLeavesAfterTwentySeconds() {
        other("mining.forge_ready", 1L);
        seconds(5);
        away(60);
        join(APPLE);
        seconds(7);
        frame();
        seconds(15);
        assertTrue(shown());
        seconds(8);
        assertEquals(false, shown());
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
        game.accept(new Facts.Chat(GameText.of("You collected 5,000 coins from selling Book to Sky in an auction!"), false));
    }

    private void manage(String... lore) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Manage Auctions"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new io.github.maltenn.skyblockultimate.domain.fact.SlotItem(10,
                "minecraft:iron_sword", null, 1, GameText.of("Hyperion"), java.util.stream.Stream.of(lore).map(GameText::of).toList()))));
        game.accept(new Facts.MenuClosed(1));
    }
}
